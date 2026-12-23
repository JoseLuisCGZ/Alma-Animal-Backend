package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.Boleta;
import com.almaanimal.api.repository.BoletaRepository;
import com.almaanimal.api.service.BoletaService;
import com.almaanimal.api.service.InvitadoService;
import java.util.Objects;
import java.util.function.Supplier;
import com.almaanimal.api.security.IdentidadSesion;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Profile("local & !prod")
@ConditionalOnProperty(name = "app.payments.mercadopago.orders-local-enabled", havingValue = "true")
public class PagoPedidoService {
    private static final String PENDIENTE = "Pendiente de pago";
    private final BoletaRepository pedidos;
    private final PagoPedidoRepository pagos;
    private final BoletaService boletas;
    private final MercadoPagoPedidosApi api;
    private final TransactionTemplate tx;
    public PagoPedidoService(BoletaRepository pedidos, PagoPedidoRepository pagos, BoletaService boletas,
            MercadoPagoPedidosApi api, PlatformTransactionManager manager) {
        this.pedidos = pedidos; this.pagos = pagos; this.boletas = boletas; this.api = api;
        this.tx = new TransactionTemplate(manager);
    }
    private Boleta propio(Long id, String correo) {
        Boleta b = pedidos.buscarParaCambiarEstado(id).orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado"));
        if (b.getInvitadoId() != null || b.getUsuario() == null || !b.getUsuario().getCorreo().equalsIgnoreCase(correo))
            throw new ResourceNotFoundException("Pedido no encontrado");
        IdentidadSesion.comprobar(b.getUsuario());
        return b;
    }
    private Boleta propioInvitado(Long id, String token, InvitadoService invitados) {
        var identidad = invitados.bloquearSesion(token);
        Boleta b = pedidos.buscarParaCambiarEstado(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado"));
        if (b.getUsuario() != null || identidad.id() == null || !Objects.equals(b.getInvitadoId(), identidad.id()))
            throw new ResourceNotFoundException("Pedido no encontrado");
        return b;
    }
    public Vista iniciar(Long id, String correo) {
        return iniciarAutorizado(id, () -> propio(id, correo));
    }
    public Vista iniciarInvitado(Long id, String token, InvitadoService invitados) {
        return iniciarAutorizado(id, () -> propioInvitado(id, token, invitados));
    }
    private Vista iniciarAutorizado(Long id, Supplier<Boleta> autorizado) {
        api.verificarConfiguracion();
        // Primero confirmar en MySQL el intento único. Si falla la red después, no se pierde la clave.
        boolean nuevo = Boolean.TRUE.equals(tx.execute(t -> {
            Boleta b = autorizado.get();
            if (pagos.existsById(id)) return false;
            if (!PENDIENTE.equals(b.getEstado()) || b.getFechaExpiracion() == null ||
                    !b.getFechaExpiracion().isAfter(LocalDateTime.now(ZoneId.of("America/Santiago"))))
                throw conflicto("El pedido no tiene una reserva vigente.");
            if (b.getTotal().signum() <= 0 || b.getTotal().stripTrailingZeros().scale() > 0)
                throw conflicto("El monto debe ser positivo y expresado en pesos chilenos enteros.");
            PagoPedido p = new PagoPedido();
            p.pedidoId = id; p.idempotencia = UUID.randomUUID().toString();
            p.referencia = "alma-pedido-" + p.idempotencia; p.total = b.getTotal();
            p.estado = "iniciando"; p.creadoUtc = LocalDateTime.now(ZoneOffset.UTC); p.actualizadoUtc = p.creadoUtc;
            pagos.saveAndFlush(p);
            return true;
        }));
        return ejecutar(id, autorizado, nuevo, false, true);
    }
    public Vista estado(Long id, String correo) {
        return estadoAutorizado(id, () -> propio(id, correo));
    }
    public Vista estadoInvitado(Long id, String token, InvitadoService invitados) {
        return estadoAutorizado(id, () -> propioInvitado(id, token, invitados));
    }
    private Vista estadoAutorizado(Long id, Supplier<Boleta> autorizado) {
        return tx.execute(t -> {
            Boleta b = autorizado.get();
            return pagos.findById(id).map(p -> vista(b, p)).orElse(null);
        });
    }
    public Vista sincronizar(Long id, String correo) { return ejecutar(id, () -> propio(id, correo), false, false, false); }
    public Vista cancelar(Long id, String correo) { return ejecutar(id, () -> propio(id, correo), false, true, false); }
    public Vista sincronizarInvitado(Long id, String token, InvitadoService invitados) {
        return ejecutar(id, () -> propioInvitado(id, token, invitados), false, false, false);
    }
    public Vista cancelarInvitado(Long id, String token, InvitadoService invitados) {
        return ejecutar(id, () -> propioInvitado(id, token, invitados), false, true, false);
    }
    private Vista ejecutar(Long id, Supplier<Boleta> autorizado, boolean nuevo, boolean cancelar, boolean iniciar) {
        api.verificarConfiguracion();
        return tx.execute(t -> {
            // Revalidar titular y sesión en cada transacción, también tras iniciar el pago.
            // El mismo bloqueo que usa la expiración y la cancelación administrativa.
            Boleta b = autorizado.get();
            PagoPedido p = pagos.findById(id).orElseThrow(() -> conflicto("Inicia primero el pago del pedido."));
            if ("Cancelado".equals(b.getEstado())) return vista(b, p);
            // La reserva puede vencer entre las dos transacciones de iniciar().
            // Aun vencida, se permite recuperar una orden existente, pero nunca crear otra.
            MercadoPagoPedidosApi.Orden o = nuevo && p.ordenMp == null && reservaVigente(b) ? api.crear(p)
                    : p.ordenMp == null ? api.recuperar(p) : api.consultar(p, p.ordenMp);
            // Solo un /iniciar explícito permite volver a enviar, tras buscar la referencia.
            // Conservamos exactamente la misma clave y referencia; nunca generamos otra.
            if (o == null && iniciar && !nuevo && p.ordenMp == null && "iniciando".equals(p.estado)
                    && reservaVigente(b)) {
                o = api.crear(p);
            }
            if (o == null) return vista(b, p); // Resultado incierto: no duplicar orden ni liberar inventario.
            if (cancelar && PENDIENTE.equals(b.getEstado()) && ("created".equals(o.estado()) || "action_required".equals(o.estado())))
                o = api.cancelar(p, o.id());
            aplicarOrden(b, p, o);
            return vista(b, p);
        });
    }
    // Solo uso interno: nunca crea una orden ni cambia la clave de idempotencia.
    // Relee bajo el mismo bloqueo que las operaciones del cliente y la expiración.
    void reconciliarPendiente(Long id) {
        api.verificarConfiguracion();
        tx.executeWithoutResult(t -> {
            Boleta b = pedidos.buscarParaCambiarEstado(id).orElse(null);
            if (b == null || !PENDIENTE.equals(b.getEstado())) return;
            PagoPedido p = pagos.findById(id).orElse(null);
            if (p == null || "canceled".equals(p.estado)) return;
            // El POST remoto pudo completarse aunque su respuesta no llegara a MySQL.
            // La referencia original permite buscar la orden sin volver a crearla.
            MercadoPagoPedidosApi.Orden o = p.ordenMp == null ? api.recuperar(p) : api.consultar(p, p.ordenMp);
            if (o != null) aplicarOrden(b, p, o);
        });
    }

    private void aplicarOrden(Boleta b, PagoPedido p, MercadoPagoPedidosApi.Orden o) {
        p.ordenMp = o.id();
        p.estado = o.cancelado() ? "canceled" : "canceled".equals(o.estado()) ? "revision" : o.estado();
        p.detalleEstado = o.detalle(); p.pagado = o.pagado();
        if ("created".equals(o.estado())) { if (o.url() != null) p.checkoutUrl = o.url(); }
        else p.checkoutUrl = null;
        p.actualizadoUtc = LocalDateTime.now(ZoneOffset.UTC);
        pagos.saveAndFlush(p);
        if (PENDIENTE.equals(b.getEstado()) && o.acreditado()) {
            b.setEstado("Confirmado"); b.setFechaExpiracion(null); pedidos.save(b);
        } else if (PENDIENTE.equals(b.getEstado()) && o.cancelado()) {
            boletas.cambiarEstado(b.getId(), "Cancelado"); // Misma transacción; repone stock una sola vez.
        }
    }

    private static boolean reservaVigente(Boleta b) {
        return PENDIENTE.equals(b.getEstado()) && b.getFechaExpiracion() != null
                && b.getFechaExpiracion().isAfter(LocalDateTime.now(ZoneId.of("America/Santiago")));
    }

    private static Vista vista(Boleta b, PagoPedido p) {
        boolean acreditado = "processed".equals(p.estado) && "accredited".equals(p.detalleEstado) &&
                p.pagado != null && p.pagado.compareTo(p.total) == 0 && !PENDIENTE.equals(b.getEstado()) && !"Cancelado".equals(b.getEstado());
        return new Vista(b.getId(), p.ordenMp, p.referencia, p.total, p.pagado, p.moneda, p.estado,
                p.detalleEstado, b.getEstado(), reservaVigente(b) && "created".equals(p.estado) ? p.checkoutUrl : null, acreditado);
    }
    private static BusinessException conflicto(String mensaje) { return new BusinessException(mensaje, HttpStatus.CONFLICT); }
    public record Vista(Long pedidoId, String ordenMp, String referencia, BigDecimal total, BigDecimal pagado,
            String moneda, String estadoPago, String detalleEstado, String estadoPedido, String checkoutUrl, boolean acreditado) {}
}
