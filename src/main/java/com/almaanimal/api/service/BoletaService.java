package com.almaanimal.api.service;

import com.almaanimal.api.dto.BoletaRequest;
import com.almaanimal.api.dto.BoletaResponse;
import com.almaanimal.api.dto.ItemRequest;
import com.almaanimal.api.dto.TarifaEnvioResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.*;
import com.almaanimal.api.repository.*;
import com.almaanimal.api.security.IdentidadSesion;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class BoletaService {
    private static final String PENDIENTE = "Pendiente de pago";
    private static final String CONFIRMADO = "Confirmado";
    private static final String PREPARACION = "En preparación";
    private static final String ENVIADO = "Enviado";
    private static final String ENTREGADO = "Entregado";
    private static final String CANCELADO = "Cancelado";
    private static final Set<String> ESTADOS = Set.of(
            PENDIENTE, CONFIRMADO, PREPARACION, ENVIADO, ENTREGADO, CANCELADO);
    private static final BigDecimal MAX_TOTAL = new BigDecimal("9999999999.99");
    private static final int MAX_PENDIENTES = 3;
    private static final int MAX_POR_PRODUCTO = 50;
    private static final int MAX_UNIDADES = 100;

    @org.springframework.beans.factory.annotation.Value("${app.catalogo.solo-floral:true}")
    private boolean soloFloral = true;

    private final BoletaRepository boletaRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final DescuentoRepository descuentoRepository;
    private final TarifaEnvioService tarifaEnvioService;

    public BoletaService(BoletaRepository boletaRepository,
                         ProductoRepository productoRepository,
                         UsuarioRepository usuarioRepository,
                         DescuentoRepository descuentoRepository,
                         TarifaEnvioService tarifaEnvioService) {
        this.boletaRepository = boletaRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
        this.descuentoRepository = descuentoRepository;
        this.tarifaEnvioService = tarifaEnvioService;
    }

    // READ_COMMITTED: contar las reservas después de adquirir el bloqueo de la cuenta,
    // sin reutilizar una instantánea anterior (por ejemplo, la lectura del cupón).
    // Solo se habilita en desarrollo hasta completar despacho y pagos.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BoletaResponse crear(BoletaRequest request, String correoUsuario) {
        if (!claveValida(request.solicitudId())) {
            throw new BusinessException("Clave de solicitud inválida", HttpStatus.BAD_REQUEST);
        }
        // Serializa las nuevas reservas de una misma cuenta, incluso en varias instancias.
        Usuario usuario = usuarioRepository.buscarCorreoParaVincular(correoUsuario)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El usuario de la sesión no existe"));
        IdentidadSesion.comprobar(usuario);
        if (usuario.getRol() != Rol.CLIENTE || !usuario.accesoHabilitado()) {
            throw new BusinessException("La cuenta no está habilitada para comprar", HttpStatus.FORBIDDEN);
        }

        return crearReserva(request, usuario, null);
    }

    // Invocado únicamente desde PedidoInvitadoService dentro de su transacción,
    // tras validar y bloquear identidad y sesión. No recibe identificadores del navegador.
    BoletaResponse crearInvitado(BoletaRequest request, InvitadoService.Identidad invitado) {
        if (!claveValida(request.solicitudId())) {
            throw new BusinessException("Clave de solicitud inválida", HttpStatus.BAD_REQUEST);
        }
        if (invitado == null || invitado.id() == null || invitado.correo() == null
                || !invitado.correo().equals(CuentaCorreoService.normalizar(request.clienteCorreo()))) {
            throw new BusinessException("Usa el correo verificado para comprar como invitado", HttpStatus.FORBIDDEN);
        }
        return crearReserva(request, null, invitado);
    }

    private BoletaResponse crearReserva(BoletaRequest request, Usuario usuario, InvitadoService.Identidad invitado) {
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Santiago"));
        String codigo = request.cupon() == null ? "" : request.cupon().trim().toUpperCase(Locale.ROOT);
        if (request.items() == null || request.items().isEmpty()) {
            throw new BusinessException("El pedido debe contener productos",
                    HttpStatus.BAD_REQUEST);
        }

        // Agrupa duplicados y adquiere bloqueos en orden estable.
        Map<String, Long> cantidades = new TreeMap<>(Comparator.comparing(BoletaService::idProductoDeLinea).thenComparing(Comparator.naturalOrder()));
        Map<String, Long> cantidadesProducto = new TreeMap<>();
        long unidades = 0;
        if (request.items().size() > 100) {
            throw new BusinessException("Demasiadas líneas en el pedido", HttpStatus.BAD_REQUEST);
        }
        for (ItemRequest item : request.items()) {
            if (item == null || item.productoId() == null
                    || !item.productoId().matches("[A-Za-z0-9][A-Za-z0-9-]{0,99}")
                    || item.cantidad() == null || item.cantidad() < 1 || item.cantidad() > MAX_POR_PRODUCTO) {
                throw new BusinessException("Producto o cantidad inválidos (máximo 50 unidades por producto)",
                        HttpStatus.BAD_REQUEST);
            }
            // Los identificadores se generan como slugs ASCII en minúsculas.
            // Evita que distintas mayúsculas eludan el límite o el orden de bloqueo.
            String idProducto = item.productoId().toLowerCase(Locale.ROOT);
            String varianteId = item.varianteId();
            if (varianteId != null && !varianteId.matches("[0-9a-f]{64}")) {
                throw new BusinessException("Identificador de variante inválido", HttpStatus.BAD_REQUEST);
            }
            String claveLinea = varianteId == null ? idProducto : idProducto + "|" + varianteId;
            cantidades.merge(claveLinea, item.cantidad().longValue(), Long::sum);
            long acumulado = cantidadesProducto.merge(idProducto, item.cantidad().longValue(), Long::sum);
            unidades += item.cantidad();
            if (acumulado > MAX_POR_PRODUCTO || unidades > MAX_UNIDADES) {
                throw new BusinessException("Máximo 50 unidades por producto y 100 por pedido", HttpStatus.BAD_REQUEST);
            }
        }

        // Se comprueba bajo el bloqueo de usuario, antes de consultar precios, cupones,
        // límites pendientes o stock. Un reintento de un pedido existente no reserva otra vez.
        String huella = huellaSolicitud(request, codigo, cantidades);
        var previo = invitado == null
                ? boletaRepository.findByUsuarioIdAndSolicitudId(usuario.getId(), request.solicitudId())
                : boletaRepository.findByInvitadoIdAndSolicitudId(invitado.id(), request.solicitudId());
        if (previo.isPresent()) {
            Boleta existente = previo.get();
            if (!huella.equals(existente.getSolicitudHuella())) {
                throw new BusinessException("La solicitud ya corresponde a otro pedido. Recupera el pedido anterior.", HttpStatus.CONFLICT);
            }
            return BoletaResponse.from(existente);
        }

        // Los reintentos históricos se resuelven arriba, sin fabricar aceptaciones.
        // Toda reserva nueva exige una aceptación explícita de la versión mostrada.
        if (!CondicionesCompra.aceptacionValida(request.condicionesAceptadas(), request.versionCondiciones())) {
            throw new BusinessException("Lee y acepta las condiciones vigentes antes de continuar. Si cambiaron, recarga la página.", HttpStatus.BAD_REQUEST);
        }
        Descuento cupon = null;
        if (!codigo.isEmpty()) {
            // Bloquea el cupón antes de contar pedidos: clientes distintos no pueden
            // consumir simultáneamente el último uso. READ_COMMITTED evita lecturas antiguas.
            cupon = descuentoRepository.findByCodigo(codigo)
                    .filter(d -> d.vigenteEn(LocalDateTime.now(ZoneId.of("America/Santiago"))))
                    .orElseThrow(() -> new BusinessException("Cupón inválido o no vigente", HttpStatus.BAD_REQUEST));
            if (cupon.getLimiteTotal() != null &&
                    boletaRepository.countByCuponAndEstadoNot(codigo, CANCELADO) >= cupon.getLimiteTotal()) {
                throw new BusinessException("El cupón alcanzó su límite de usos", HttpStatus.CONFLICT);
            }
            if (invitado != null && cupon.getLimiteCliente() != null) {
                throw new BusinessException("Este cupón requiere una cuenta de cliente", HttpStatus.FORBIDDEN);
            }
            if (cupon.getLimiteCliente() != null &&
                    boletaRepository.countByCuponAndUsuarioIdAndEstadoNot(codigo, usuario.getId(), CANCELADO) >= cupon.getLimiteCliente()) {
                throw new BusinessException("Ya alcanzaste el límite de usos de este cupón", HttpStatus.CONFLICT);
            }
        }
        TarifaEnvioResponse tarifa = tarifaEnvioService.cotizar(request.envioRegion());
        // Incluye pagos en revisión: no se libera inventario por una expiración incierta.
        if (invitado != null && boletaRepository.countByInvitadoIdAndEstado(invitado.id(), PENDIENTE) >= 1) {
            throw new BusinessException("Ya tienes una reserva pendiente. Recupera tu pedido antes de crear otro.", HttpStatus.CONFLICT);
        }
        if (invitado == null && boletaRepository.countByUsuarioIdAndEstado(usuario.getId(), PENDIENTE) >= MAX_PENDIENTES) {
            throw new BusinessException("Tienes tres o más pedidos pendientes. Revisa Mis pedidos antes de crear otro.",
                    HttpStatus.CONFLICT);
        }
        Boleta boleta = new Boleta();
        boleta.setUsuario(usuario);
        boleta.setInvitadoId(invitado == null ? null : invitado.id());
        boleta.setSolicitudId(request.solicitudId());
        boleta.setSolicitudHuella(huella);
        boleta.registrarCondiciones(CondicionesCompra.VERSION, LocalDateTime.now(java.time.ZoneOffset.UTC));
        boleta.setClienteNombre(request.clienteNombre().trim());
        boleta.setClienteCorreo(invitado == null ? request.clienteCorreo().trim() : invitado.correo());
        boleta.setClienteTelefono(request.clienteTelefono());
        boleta.setEnvioRegion(tarifa.regionNombre());
        boleta.setEnvioComuna(request.envioComuna());
        boleta.setEnvioDireccion(request.envioDireccion());
        boleta.setEstado(PENDIENTE);

        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<String, Long> entrada : cantidades.entrySet()) {
            int cantidad = entrada.getValue().intValue();
            String idProducto = idProductoDeLinea(entrada.getKey());
            String varianteId = idVarianteDeLinea(entrada.getKey());
            Producto producto = productoRepository.buscarParaActualizarStock(idProducto)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Producto no encontrado: " + idProducto));
            if (!CatalogoLanzamiento.productoVisible(producto, soloFloral)) {
                throw new BusinessException("Producto no disponible en el catálogo actual", HttpStatus.CONFLICT);
            }
            var variante = InventarioVariantes.comprobar(producto, varianteId, cantidad);
            DetalleBoleta detalle = new DetalleBoleta();
            if (variante != null) {
                detalle.setVarianteId(varianteId);
                detalle.setVarianteColor(variante.color());
                detalle.setVarianteTalla(variante.talla());
            }
            detalle.setProducto(producto);
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(producto.getPrecio());
            boleta.agregarDetalle(detalle);
            subtotal = subtotal.add(producto.getPrecio().multiply(BigDecimal.valueOf(cantidad)));
        }

        if (subtotal.compareTo(MAX_TOTAL) > 0) {
            throw new BusinessException("El total excede el límite permitido", HttpStatus.BAD_REQUEST);
        }
        if (cupon != null && cupon.getCompraMinima() != null && subtotal.compareTo(cupon.getCompraMinima()) < 0) {
            throw new BusinessException("El subtotal de productos no alcanza la compra mínima del cupón", HttpStatus.BAD_REQUEST);
        }
        // El cupón descuenta productos, no el despacho.
        boleta.setSubtotal(subtotal);
        BigDecimal descuento = cupon == null ? BigDecimal.ZERO : subtotal
                .multiply(BigDecimal.valueOf(cupon.getPorcentaje()))
                .movePointLeft(2).setScale(0, RoundingMode.HALF_UP);
        boleta.setCupon(cupon == null ? null : codigo);
        boleta.setDescuento(descuento);
        BigDecimal total = subtotal.subtract(descuento).add(tarifa.costo());
        if (total.compareTo(MAX_TOTAL) > 0) {
            throw new BusinessException("El total con despacho excede el límite permitido", HttpStatus.BAD_REQUEST);
        }
        // Se han validado todos los importes y límites; los productos siguen bloqueados.
        for (DetalleBoleta detalle : boleta.getDetalles()) {
            Producto producto = detalle.getProducto();
            InventarioVariantes.reservar(producto, detalle.getVarianteId(), detalle.getCantidad());
        }
        boleta.setCostoEnvio(tarifa.costo());
        boleta.setTotal(total);
        boleta.setFecha(ahora);
        boleta.setFechaExpiracion(ahora.plusMinutes(30));
        return BoletaResponse.from(boletaRepository.save(boleta));
    }

    private static boolean claveValida(String clave) {
        return clave != null && clave.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    }

    private static String idProductoDeLinea(String clave) {
        int separador = clave.indexOf('|');
        return separador < 0 ? clave : clave.substring(0, separador);
    }
    private static String idVarianteDeLinea(String clave) {
        int separador = clave.indexOf('|');
        return separador < 0 ? null : clave.substring(separador + 1);
    }

    // Formato v1: conserva las huellas antiguas sin variantes; incluye la variante en la clave de línea.
    // No incluye precios del cliente ni valores mutables como stock o tarifa actual.
    private static void campoHuella(StringBuilder texto, String valor) {
        if (valor == null) texto.append("-1:");
        else texto.append(valor.length()).append(':').append(valor);
    }
    static String huellaSolicitud(BoletaRequest r, String codigo, Map<String, Long> cantidades) {
        StringBuilder texto = new StringBuilder("v1:");
        campoHuella(texto, r.clienteNombre().trim());
        campoHuella(texto, r.clienteCorreo().trim());
        campoHuella(texto, r.clienteTelefono());
        campoHuella(texto, r.envioRegion());
        campoHuella(texto, r.envioComuna());
        campoHuella(texto, r.envioDireccion());
        campoHuella(texto, codigo);
        // No alterar las huellas de solicitudes históricas sin aceptación.
        if (r.condicionesAceptadas() != null || r.versionCondiciones() != null) {
            campoHuella(texto, "condiciones-v1");
            campoHuella(texto, r.condicionesAceptadas() == null ? null : r.condicionesAceptadas().toString());
            campoHuella(texto, r.versionCondiciones());
        }
        cantidades.forEach((id, cantidad) -> {
            campoHuella(texto, id);
            campoHuella(texto, cantidad.toString());
        });
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(texto.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }

    @Transactional(readOnly = true)
    public BoletaResponse recuperarSolicitud(String clave, String correo) {
        if (!claveValida(clave)) {
            throw new BusinessException("Clave de solicitud inválida", HttpStatus.BAD_REQUEST);
        }
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Cuenta no encontrada"));
        IdentidadSesion.comprobar(usuario);
        if (usuario.getRol() != Rol.CLIENTE || !usuario.accesoHabilitado()) {
            throw new BusinessException("La cuenta no está habilitada para comprar", HttpStatus.FORBIDDEN);
        }
        return boletaRepository.findByUsuarioIdAndSolicitudId(usuario.getId(), clave)
                .map(BoletaResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró un pedido para esta solicitud"));
    }

    BoletaResponse obtenerInvitado(Long id, InvitadoService.Identidad invitado) {
        return boletaRepository.findByIdAndInvitadoId(id, invitado.id())
                .map(BoletaResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado"));
    }

    List<BoletaResponse> listarInvitado(InvitadoService.Identidad invitado) {
        return boletaRepository.findTop20ByInvitadoIdOrderByIdDesc(invitado.id())
                .stream().map(BoletaResponse::from).toList();
    }

    BoletaResponse recuperarSolicitudInvitado(String clave, InvitadoService.Identidad invitado) {
        if (!claveValida(clave)) {
            throw new BusinessException("Clave de solicitud inválida", HttpStatus.BAD_REQUEST);
        }
        return boletaRepository.findByInvitadoIdAndSolicitudId(invitado.id(), clave)
                .map(BoletaResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró un pedido para esta solicitud"));
    }

    @Transactional(readOnly = true)
    public List<BoletaResponse> listar() {
        return boletaRepository.findAllByOrderByFechaDesc().stream()
                .map(BoletaResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BoletaResponse obtener(Long id) {
        return BoletaResponse.from(boletaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado: " + id)));
    }

    @Transactional(readOnly = true)
    public List<BoletaResponse> listarPorCorreo(String correo) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        IdentidadSesion.comprobar(usuario);
        return boletaRepository.findByUsuarioIdOrderByFechaDesc(usuario.getId())
                .stream().map(BoletaResponse::from).toList();
    }

    @Transactional
    public BoletaResponse cambiarEstado(Long id, String estado) {
        if (estado == null || !ESTADOS.contains(estado)) {
            throw new BusinessException("Estado no válido", HttpStatus.BAD_REQUEST);
        }
        Boleta boleta = boletaRepository.buscarParaCambiarEstado(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado: " + id));
        String actual = boleta.getEstado();
        if (actual.equals(estado)) return BoletaResponse.from(boleta);

        // Ningún endpoint administrativo puede confirmar un pago pendiente.
        boolean permitido = switch (actual) {
            case PENDIENTE -> CANCELADO.equals(estado);
            case CONFIRMADO -> PREPARACION.equals(estado);
            case PREPARACION -> ENVIADO.equals(estado);
            case ENVIADO -> ENTREGADO.equals(estado);
            default -> false;
        };
        if (!permitido) {
            throw new BusinessException("Transición de estado no permitida: " + actual + " -> " + estado,
                    HttpStatus.CONFLICT);
        }
        if (ENVIADO.equals(estado) && (boleta.getCodigoSeguimiento() == null
                || boleta.getCodigoSeguimiento().isBlank())) {
            throw new BusinessException("Registra el código de seguimiento antes de marcar como enviado",
                    HttpStatus.CONFLICT);
        }
        if (CANCELADO.equals(estado)) {
            if (boletaRepository.tienePagoSinCancelar(id)) {
                throw new BusinessException("El pedido tiene un pago asociado. Verifica o cancela primero la orden de Mercado Pago.", HttpStatus.CONFLICT);
            }
            reponerStock(boleta);
        }
        boleta.setEstado(estado);
        return BoletaResponse.from(boletaRepository.save(boleta));
    }

    @Transactional
    public BoletaResponse actualizarSeguimiento(Long id, String codigo) {
        if (codigo == null || codigo.isBlank() || codigo.length() > 100) {
            throw new BusinessException("Código de seguimiento inválido", HttpStatus.BAD_REQUEST);
        }
        Boleta boleta = boletaRepository.buscarParaCambiarEstado(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido no encontrado: " + id));
        if (!Set.of(PREPARACION, ENVIADO).contains(boleta.getEstado())) {
            throw new BusinessException("El seguimiento solo se registra en preparación o enviado",
                    HttpStatus.CONFLICT);
        }
        boleta.setCodigoSeguimiento(codigo.trim());
        return BoletaResponse.from(boletaRepository.save(boleta));
    }

    // La tarea programada llama este método a través del proxy transaccional.
    @Transactional
    public boolean expirarReserva(Long id, LocalDateTime ahora) {
        Boleta boleta = boletaRepository.buscarParaCambiarEstado(id).orElse(null);
        if (boleta == null || !PENDIENTE.equals(boleta.getEstado())
                || boleta.getFechaExpiracion() == null
                || boleta.getFechaExpiracion().isAfter(ahora)
                || boletaRepository.tienePagoSinCancelar(id)) return false;
        reponerStock(boleta);
        boleta.setEstado(CANCELADO);
        boletaRepository.save(boleta);
        return true;
    }

    private void reponerStock(Boleta boleta) {
        List<DetalleBoleta> detalles = boleta.getDetalles().stream()
                .sorted(Comparator.comparing(d -> d.getProducto().getId())).toList();
        for (DetalleBoleta detalle : detalles) {
            String id = detalle.getProducto().getId();
            Producto producto = productoRepository.buscarParaActualizarStock(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + id));
            InventarioVariantes.reponer(producto, detalle.getVarianteId(), detalle.getCantidad());
        }
    }
}
