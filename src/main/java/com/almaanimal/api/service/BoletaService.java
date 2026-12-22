package com.almaanimal.api.service;

import com.almaanimal.api.dto.BoletaRequest;
import com.almaanimal.api.dto.BoletaResponse;
import com.almaanimal.api.dto.ItemRequest;
import com.almaanimal.api.dto.TarifaEnvioResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.*;
import com.almaanimal.api.repository.*;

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
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Santiago"));
        String codigo = request.cupon() == null ? "" : request.cupon().trim().toUpperCase(Locale.ROOT);
        Descuento cupon = null;
        if (!codigo.isEmpty()) {
            cupon = descuentoRepository.findByCodigo(codigo)
                    .filter(d -> d.vigenteEn(ahora))
                    .orElseThrow(() -> new BusinessException("Cupón inválido o no vigente", HttpStatus.BAD_REQUEST));
        }

        // Serializa las nuevas reservas de una misma cuenta, incluso en varias instancias.
        Usuario usuario = usuarioRepository.buscarCorreoParaVincular(correoUsuario)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El usuario de la sesión no existe"));
        if (usuario.getRol() != Rol.CLIENTE || !usuario.accesoHabilitado()) {
            throw new BusinessException("La cuenta no está habilitada para comprar", HttpStatus.FORBIDDEN);
        }

        if (request.items() == null || request.items().isEmpty()) {
            throw new BusinessException("El pedido debe contener productos",
                    HttpStatus.BAD_REQUEST);
        }

        // Agrupa duplicados y adquiere bloqueos en orden estable.
        Map<String, Long> cantidades = new TreeMap<>();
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
            long acumulado = cantidades.merge(idProducto, item.cantidad().longValue(), Long::sum);
            unidades += item.cantidad();
            if (acumulado > MAX_POR_PRODUCTO || unidades > MAX_UNIDADES) {
                throw new BusinessException("Máximo 50 unidades por producto y 100 por pedido", HttpStatus.BAD_REQUEST);
            }
        }

        TarifaEnvioResponse tarifa = tarifaEnvioService.cotizar(request.envioRegion());
        // Incluye pagos en revisión: no se libera inventario por una expiración incierta.
        if (boletaRepository.countByUsuarioIdAndEstado(usuario.getId(), PENDIENTE) >= MAX_PENDIENTES) {
            throw new BusinessException("Tienes tres o más pedidos pendientes. Revisa Mis pedidos antes de crear otro.",
                    HttpStatus.CONFLICT);
        }
        Boleta boleta = new Boleta();
        boleta.setUsuario(usuario);
        boleta.setClienteNombre(request.clienteNombre().trim());
        boleta.setClienteCorreo(request.clienteCorreo().trim());
        boleta.setClienteTelefono(request.clienteTelefono());
        boleta.setEnvioRegion(tarifa.regionNombre());
        boleta.setEnvioComuna(request.envioComuna());
        boleta.setEnvioDireccion(request.envioDireccion());
        boleta.setEstado(PENDIENTE);

        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<String, Long> entrada : cantidades.entrySet()) {
            int cantidad = entrada.getValue().intValue();
            Producto producto = productoRepository.buscarParaActualizarStock(entrada.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Producto no encontrado: " + entrada.getKey()));
            if (!producto.isActivo()) {
                throw new BusinessException("Producto no disponible", HttpStatus.CONFLICT);
            }
            if (producto.getStock() < cantidad) {
                throw new BusinessException("Stock insuficiente para " + producto.getNombre(),
                        HttpStatus.CONFLICT);
            }
            producto.setStock(producto.getStock() - cantidad);
            DetalleBoleta detalle = new DetalleBoleta();
            detalle.setProducto(producto);
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(producto.getPrecio());
            boleta.agregarDetalle(detalle);
            subtotal = subtotal.add(producto.getPrecio().multiply(BigDecimal.valueOf(cantidad)));
        }

        if (subtotal.compareTo(MAX_TOTAL) > 0) {
            throw new BusinessException("El total excede el límite permitido", HttpStatus.BAD_REQUEST);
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
        boleta.setCostoEnvio(tarifa.costo());
        boleta.setTotal(total);
        boleta.setFecha(ahora);
        boleta.setFechaExpiracion(ahora.plusMinutes(30));
        return BoletaResponse.from(boletaRepository.save(boleta));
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
            long nuevoStock = (long) producto.getStock() + detalle.getCantidad();
            if (nuevoStock > Integer.MAX_VALUE) {
                throw new BusinessException("No se puede reponer el stock", HttpStatus.CONFLICT);
            }
            producto.setStock((int) nuevoStock);
        }
    }
}
