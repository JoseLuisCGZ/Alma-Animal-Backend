package com.almaanimal.api.pagos;

import com.almaanimal.api.dto.BoletaResponse;
import com.almaanimal.api.service.BoletaService;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@Profile("local & !prod")
@ConditionalOnProperty(name = "app.mail.local-test-enabled", havingValue = "true")
public class CorreoCompraLocal {
    private static final Logger LOG = LoggerFactory.getLogger(CorreoCompraLocal.class);
    private static final Set<String> CONFIRMADOS = Set.of("Confirmado", "En preparación", "Enviado", "Entregado");
    private final JdbcTemplate db;
    private final BoletaService boletas;
    private final JavaMailSender correo;
    private final String remitente, destinatario;
    private final long desdePedido;

    public CorreoCompraLocal(JdbcTemplate db, BoletaService boletas, JavaMailSender correo,
            @Value("${spring.mail.username:}") String remitente,
            @Value("${app.mail.test-recipient:}") String destinatario,
            @Value("${app.mail.after-order-id:9223372036854775807}") long desdePedido) {
        this.db = db; this.boletas = boletas; this.correo = correo;
        this.remitente = direccionUnica(remitente); this.destinatario = direccionUnica(destinatario);
        if (desdePedido < 0) throw new IllegalArgumentException("Limite de pedidos invalido");
        this.desdePedido = desdePedido;
    }

    private static String direccionUnica(String entrada) {
        String valor = entrada.trim();
        // Solo una dirección literal; nunca una lista ni encabezados proporcionados por el cliente.
        if (!valor.matches("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}"))
            throw new IllegalArgumentException("Configura una direccion de correo de prueba valida");
        return valor;
    }

    @Scheduled(initialDelay = 12000, fixedDelay = 15000)
    public void enviarConfirmaciones() {
        // Lee únicamente pagos acreditados y persistidos. No depende de React ni de una sesión.
        var ids = db.queryForList("""
                SELECT p.pedido_id FROM pagos_pedido p JOIN pedidos b ON b.id = p.pedido_id
                WHERE p.pedido_id > ? AND p.estado = 'processed' AND p.detalle_estado = 'accredited'
                  AND p.moneda = 'CLP' AND p.orden_mp IS NOT NULL
                  AND p.pagado = p.total AND p.total = b.total AND p.total > 0
                  AND b.estado IN ('Confirmado', 'En preparación', 'Enviado', 'Entregado')
                  AND NOT EXISTS (SELECT 1 FROM correos_compra c WHERE c.pedido_id = p.pedido_id)
                ORDER BY p.pedido_id LIMIT 3
                """, Long.class, desdePedido);
        for (Long id : ids) {
            try { enviar(id); }
            catch (RuntimeException ex) {
                LOG.warn("No se pudo gestionar el correo del pedido {} ({}).", id, ex.getClass().getSimpleName());
            }
        }
    }

    void enviar(Long id) {
        BoletaResponse pedido = boletas.obtener(id);
        if (!CONFIRMADOS.contains(pedido.estado())) return;
        SimpleMailMessage mensaje = mensaje(pedido, remitente, destinatario);
        // INSERT autocommit antes de SMTP. PK única: otro proceso o reinicio no vuelve a enviarlo.
        // Si se pierde la respuesta SMTP, dejamos el caso para revisión, no repetimos a ciegas.
        try {
            db.update("INSERT INTO correos_compra (pedido_id, estado, creado_utc, actualizado_utc) VALUES (?, 'enviando', UTC_TIMESTAMP(), UTC_TIMESTAMP())", id);
        } catch (DuplicateKeyException ex) { return; }
        try {
            correo.send(mensaje);
        } catch (RuntimeException ex) {
            db.update("UPDATE correos_compra SET estado='revision', actualizado_utc=UTC_TIMESTAMP() WHERE pedido_id=? AND estado='enviando'", id);
            LOG.warn("Correo del pedido {} requiere revision ({}).", id, ex.getClass().getSimpleName());
            return;
        }
        db.update("UPDATE correos_compra SET estado='enviado', enviado_utc=UTC_TIMESTAMP(), actualizado_utc=UTC_TIMESTAMP() WHERE pedido_id=? AND estado='enviando'", id);
    }

    static SimpleMailMessage mensaje(BoletaResponse p, String desde, String hasta) {
        SimpleMailMessage m = new SimpleMailMessage();
        m.setFrom(desde); m.setTo(hasta);
        m.setSubject("[PRUEBA] Alma Animal - Pedido #" + p.id() + " confirmado");
        StringBuilder t = new StringBuilder("Alma Animal\n\nGracias por tu compra de prueba.\n");
        t.append("Hemos verificado el pago del pedido #").append(p.id()).append(".\n\nProductos:\n");
        for (var d : p.detalles()) {
            t.append(d.productoNombre());
            if (d.varianteColor() != null && !d.varianteColor().isBlank()) t.append(" · Color: ").append(d.varianteColor());
            if (d.varianteTalla() != null && !d.varianteTalla().isBlank()) t.append(" · Talla: ").append(d.varianteTalla());
            t.append(" x ").append(d.cantidad()).append(" — ")
                    .append(clp(d.subtotal())).append('\n');
        }
        t.append("\nSubtotal: ").append(clp(p.subtotal()))
                .append("\nDescuento: ").append(clp(p.descuento()))
                .append("\nDespacho: ").append(clp(p.costoEnvio()))
                .append("\nTotal acreditado: ").append(clp(p.total()))
                .append("\n\nConsulta Mis pedidos en Alma Animal: http://localhost:5173/mi-cuenta")
                .append("\nSi compraste como invitado, verifica nuevamente tu correo en: http://localhost:5173/pedidos-invitado")
                .append("\n\nEntorno academico. No se realizo un cobro real. Este correo no es una boleta tributaria.");
        m.setText(t.toString());
        return m;
    }

    private static String clp(BigDecimal importe) {
        if (importe == null) return "$0";
        var formato = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-CL"));
        formato.setMaximumFractionDigits(2); formato.setMinimumFractionDigits(0);
        return "$" + formato.format(importe) + " CLP";
    }
}
