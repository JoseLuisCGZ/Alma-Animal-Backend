package com.almaanimal.api.service;

import com.almaanimal.api.dto.*;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.*;
import com.almaanimal.api.repository.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BoletaServiceTest {
    @Mock BoletaRepository boletaRepository;
    @Mock ProductoRepository productoRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock DescuentoRepository descuentoRepository;
    @Mock TarifaEnvioService tarifaEnvioService;
    @InjectMocks BoletaService servicio;
    private static final String CORREO = "cliente@example.com";

    private Usuario usuario() {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setNombre("Cliente");
        u.setApellidos("Demo");
        u.setCorreo(CORREO);
        u.setRol(Rol.CLIENTE);
        u.marcarCorreoVerificado();
        return u;
    }
    private Producto producto(int stock) {
        Producto p = new Producto();
        p.setId("floral-prueba");
        p.setNombre("Preparado de prueba");
        p.setPrecio(new BigDecimal("10000"));
        p.setStock(stock);
        Categoria c = new Categoria();
        c.setNombre("Terapia floral");
        p.setCategoria(c);
        return p;
    }
    private BoletaRequest solicitud(List<ItemRequest> items, String cupon) {
        return new BoletaRequest("Cliente Demo", CORREO, null,
                "Región Metropolitana", "Santiago", "Dirección ficticia", items, cupon);
    }
    private BoletaRequest solicitud(int cantidad) {
        return solicitud(List.of(new ItemRequest("floral-prueba", cantidad)), null);
    }
    private void prepararUsuario() {
        when(usuarioRepository.buscarCorreoParaVincular(CORREO)).thenReturn(Optional.of(usuario()));
    }
    private void prepararTarifa() {
        when(tarifaEnvioService.cotizar("Región Metropolitana"))
                .thenReturn(new TarifaEnvioResponse("metropolitana", "Región Metropolitana de Santiago",
                        new BigDecimal("3990"), true));
    }
    private void prepararProducto(Producto p) {
        when(productoRepository.buscarParaActualizarStock(p.getId())).thenReturn(Optional.of(p));
    }
    private void prepararGuardado() {
        when(boletaRepository.save(any(Boleta.class))).thenAnswer(i -> i.getArgument(0));
    }
    private Boleta pedido(String estado, Producto p) {
        Boleta b = new Boleta();
        b.setId(9L);
        b.setEstado(estado);
        b.setUsuario(usuario());
        DetalleBoleta d = new DetalleBoleta();
        d.setProducto(p);
        d.setCantidad(2);
        d.setPrecioUnitario(p.getPrecio());
        b.agregarDetalle(d);
        return b;
    }
    private void prepararPedido(Boleta b) {
        when(boletaRepository.buscarParaCambiarEstado(9L)).thenReturn(Optional.of(b));
    }
    @Test void creaPendienteYReservaStock() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); prepararProducto(p); prepararGuardado();
        BoletaResponse r = servicio.crear(solicitud(2), CORREO);
        assertEquals("Pendiente de pago", r.estado());
        assertEquals(3, p.getStock());
        assertEquals(0, new BigDecimal("23990").compareTo(r.total()));
        assertEquals(r.fecha().plusMinutes(30), r.fechaExpiracion());
        assertEquals(0, r.descuento().signum());
        assertEquals(0, new BigDecimal("3990").compareTo(r.costoEnvio()));
    }
    @Test void rechazaStockInsuficiente() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(1); prepararProducto(p);
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(2), CORREO));
        assertEquals(1, p.getStock());
        verify(boletaRepository, never()).save(any());
    }
    @Test void rechazaProductoInactivo() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); p.setActivo(false); prepararProducto(p);
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(2), CORREO));
        assertEquals(5, p.getStock());
        verify(boletaRepository, never()).save(any());
    }
    @Test void rechazaProductoInexistente() {
        prepararUsuario(); prepararTarifa();
        when(productoRepository.buscarParaActualizarStock("floral-prueba")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> servicio.crear(solicitud(1), CORREO));
    }
    @Test void agrupaProductosRepetidos() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(10); prepararProducto(p); prepararGuardado();
        BoletaResponse r = servicio.crear(solicitud(List.of(new ItemRequest(p.getId(), 2),
                new ItemRequest(p.getId(), 3)), null), CORREO);
        assertEquals(5, p.getStock()); assertEquals(1, r.detalles().size());
        assertEquals(5, r.detalles().getFirst().cantidad());
        verify(productoRepository, times(1)).buscarParaActualizarStock(p.getId());
    }
    @Test void rechazaCuponHeredado() {
        when(descuentoRepository.findByCodigo("AQUA10")).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> servicio.crear(
                solicitud(List.of(new ItemRequest("floral-prueba", 1)), "AQUA10"), CORREO));
        verifyNoInteractions(boletaRepository, productoRepository, usuarioRepository);
    }
    @Test void rechazaPedidoVacio() {
        prepararUsuario();
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(List.of(), null), CORREO));
        verifyNoInteractions(boletaRepository, productoRepository);
    }
    @Test void cancelarReponeUnaSolaVez() {
        Producto p = producto(3); Boleta b = pedido("Pendiente de pago", p);
        prepararPedido(b); prepararProducto(p); prepararGuardado();
        assertEquals("Cancelado", servicio.cambiarEstado(9L, "Cancelado").estado());
        assertEquals("Cancelado", servicio.cambiarEstado(9L, "Cancelado").estado());
        assertEquals(5, p.getStock());
        verify(productoRepository, times(1)).buscarParaActualizarStock(p.getId());
        verify(boletaRepository, times(1)).save(b);
    }
    @Test void impideConfirmarSinPago() {
        Boleta b = pedido("Pendiente de pago", producto(3)); prepararPedido(b);
        assertThrows(BusinessException.class, () -> servicio.cambiarEstado(9L, "Confirmado"));
        verify(boletaRepository, never()).save(any());
    }
    @Test void impideReactivarCancelado() {
        prepararPedido(pedido("Cancelado", producto(5)));
        assertThrows(BusinessException.class, () -> servicio.cambiarEstado(9L, "Pendiente de pago"));
    }
    @Test void impideCancelarPedidoPagadoHastaIntegrarReembolsos() {
        prepararPedido(pedido("Confirmado", producto(3)));
        assertThrows(BusinessException.class, () -> servicio.cambiarEstado(9L, "Cancelado"));
    }
    @Test void permiteAvanzarPedidoConfirmado() {
        Boleta b = pedido("Confirmado", producto(3)); prepararPedido(b); prepararGuardado();
        assertEquals("En preparación", servicio.cambiarEstado(9L, "En preparación").estado());
        assertEquals("DEMO-123", servicio.actualizarSeguimiento(9L, "DEMO-123").codigoSeguimiento());
        assertEquals("Enviado", servicio.cambiarEstado(9L, "Enviado").estado());
        assertEquals("Entregado", servicio.cambiarEstado(9L, "Entregado").estado());
        verifyNoInteractions(productoRepository);
    }
    @Test void impideSaltarEtapas() {
        prepararPedido(pedido("Confirmado", producto(3)));
        assertThrows(BusinessException.class, () -> servicio.cambiarEstado(9L, "Entregado"));
    }
    @Test void rechazaEstadoInvalido() {
        assertThrows(BusinessException.class, () -> servicio.cambiarEstado(9L, "Inventado"));
        verifyNoInteractions(boletaRepository);
    }
    @Test void rechazaPedidoInexistente() {
        when(boletaRepository.buscarParaCambiarEstado(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> servicio.cambiarEstado(99L, "Cancelado"));
    }
    @Test void aplicaCuponVigente() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); prepararProducto(p); prepararGuardado();
        Descuento d = new Descuento(); d.setCodigo("ALMA10"); d.setPorcentaje(10);
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        BoletaResponse r = servicio.crear(solicitud(List.of(new ItemRequest(p.getId(), 2)), "alma10"), CORREO);
        assertEquals("ALMA10", r.cupon());
        assertEquals(0, new BigDecimal("2000").compareTo(r.descuento()));
        assertEquals(0, new BigDecimal("21990").compareTo(r.total()));
        assertEquals(3, p.getStock());
    }
    @Test void redondeaCuponAPesosEnteros() {
        prepararUsuario();
        prepararTarifa();

        Producto p = producto(5);
        p.setPrecio(new BigDecimal("8990"));

        prepararProducto(p);
        prepararGuardado();

        Descuento d = new Descuento();
        d.setCodigo("ALMA15");
        d.setPorcentaje(15);

        when(descuentoRepository.findByCodigo("ALMA15"))
                .thenReturn(Optional.of(d));

        BoletaResponse r = servicio.crear(
                solicitud(
                    List.of(new ItemRequest(p.getId(), 1)),
                    "ALMA15"
                ),
                CORREO
        );

        assertEquals(0, new BigDecimal("1349")
                .compareTo(r.descuento()));

        assertEquals(0, new BigDecimal("11631")
                .compareTo(r.total()));

        assertEquals(4, p.getStock());
    }

    @Test void rechazaCuponDesactivado() {
        Descuento d = new Descuento(); d.setActivo(false); d.setPorcentaje(10);
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        assertThrows(BusinessException.class, () -> servicio.crear(
                solicitud(List.of(new ItemRequest("floral-prueba", 1)), "ALMA10"), CORREO));
        verifyNoInteractions(boletaRepository, productoRepository, usuarioRepository);
    }
    @Test void rechazaCuponVencido() {
        Descuento d = new Descuento(); d.setPorcentaje(10); d.setFechaFin(LocalDateTime.of(2000, 1, 1, 0, 0));
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        assertThrows(BusinessException.class, () -> servicio.crear(
                solicitud(List.of(new ItemRequest("floral-prueba", 1)), "ALMA10"), CORREO));
        verifyNoInteractions(boletaRepository, productoRepository, usuarioRepository);
    }
    @Test void reservaVencidaReponeSoloUnaVez() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 2, 10, 0);
        Producto p = producto(3); Boleta b = pedido("Pendiente de pago", p);
        b.setFechaExpiracion(ahora); prepararPedido(b); prepararProducto(p); prepararGuardado();
        assertTrue(servicio.expirarReserva(9L, ahora));
        assertFalse(servicio.expirarReserva(9L, ahora));
        assertEquals(5, p.getStock()); assertEquals("Cancelado", b.getEstado());
        verify(boletaRepository, times(1)).save(b);
    }
    @Test void reservaNoVencidaSeConserva() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 2, 10, 0);
        Boleta b = pedido("Pendiente de pago", producto(3)); b.setFechaExpiracion(ahora.plusMinutes(1));
        prepararPedido(b); assertFalse(servicio.expirarReserva(9L, ahora));
        verifyNoInteractions(productoRepository); verify(boletaRepository, never()).save(any());
    }
    @Test void reservaConfirmadaNoSeCancela() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 2, 10, 0);
        Boleta b = pedido("Confirmado", producto(3)); b.setFechaExpiracion(ahora.minusMinutes(1));
        prepararPedido(b); assertFalse(servicio.expirarReserva(9L, ahora));
        verifyNoInteractions(productoRepository); verify(boletaRepository, never()).save(any());
    }
    @Test void rechazaRegionSinDespachoAntesDeReservarStock() {
        prepararUsuario();
        when(tarifaEnvioService.cotizar("Región Metropolitana"))
                .thenThrow(new BusinessException("Sin tarifa", org.springframework.http.HttpStatus.BAD_REQUEST));
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(1), CORREO));
        verifyNoInteractions(productoRepository, boletaRepository);
    }
    @Test void impideDespacharSinSeguimiento() {
        prepararPedido(pedido("En preparación", producto(3)));
        assertThrows(BusinessException.class, () -> servicio.cambiarEstado(9L, "Enviado"));
        verify(boletaRepository, never()).save(any());
    }
    @Test void noRegistraSeguimientoEnPedidoPendiente() {
        prepararPedido(pedido("Pendiente de pago", producto(3)));
        assertThrows(BusinessException.class, () -> servicio.actualizarSeguimiento(9L, "DEMO"));
        verify(boletaRepository, never()).save(any());
    }
    @Test void noCancelaPedidoConPagoSinResolver() {
        Boleta b = pedido("Pendiente de pago", producto(3)); prepararPedido(b);
        when(boletaRepository.tienePagoSinCancelar(9L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> servicio.cambiarEstado(9L, "Cancelado"));
        verifyNoInteractions(productoRepository);
    }
    @Test void limitaReservasPendientesAntesDeTocarStock() {
        prepararUsuario(); prepararTarifa();
        when(boletaRepository.countByUsuarioIdAndEstado(1L, "Pendiente de pago")).thenReturn(3L);
        BusinessException ex = assertThrows(BusinessException.class, () -> servicio.crear(solicitud(1), CORREO));
        assertEquals(org.springframework.http.HttpStatus.CONFLICT, ex.getStatus());
        verifyNoInteractions(productoRepository);
        verify(boletaRepository, never()).save(any());
    }
    @Test void admiteReservaSiSoloHayDosPendientes() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); prepararProducto(p); prepararGuardado();
        when(boletaRepository.countByUsuarioIdAndEstado(1L, "Pendiente de pago")).thenReturn(2L);
        assertEquals("Pendiente de pago", servicio.crear(solicitud(1), CORREO).estado());
        assertEquals(4, p.getStock());
        var orden = inOrder(usuarioRepository, boletaRepository, productoRepository);
        orden.verify(usuarioRepository).buscarCorreoParaVincular(CORREO);
        orden.verify(boletaRepository).countByUsuarioIdAndEstado(1L, "Pendiente de pago");
        orden.verify(productoRepository).buscarParaActualizarStock(p.getId());
    }
    @Test void rechazaCuentaBloqueada() {
        Usuario u = usuario(); u.cambiarBloqueo(true);
        when(usuarioRepository.buscarCorreoParaVincular(CORREO)).thenReturn(Optional.of(u));
        BusinessException ex = assertThrows(BusinessException.class, () -> servicio.crear(solicitud(1), CORREO));
        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, ex.getStatus());
        verifyNoInteractions(boletaRepository, productoRepository, tarifaEnvioService);
    }
    @Test void rechazaCantidadExcesivaPorProducto() {
        prepararUsuario();
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(51), CORREO));
        verifyNoInteractions(boletaRepository, productoRepository, tarifaEnvioService);
    }
    @Test void limiteAcumuladoNoSeEludeConMayusculas() {
        prepararUsuario();
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(List.of(
                new ItemRequest("floral-prueba", 30), new ItemRequest("FLORAL-PRUEBA", 21)), null), CORREO));
        verifyNoInteractions(boletaRepository, productoRepository, tarifaEnvioService);
    }
    @Test void rechazaMasDeCienUnidadesTotales() {
        prepararUsuario();
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(List.of(
                new ItemRequest("floral-prueba", 50), new ItemRequest("otro", 50),
                new ItemRequest("tercero", 1)), null), CORREO));
        verifyNoInteractions(boletaRepository, productoRepository, tarifaEnvioService);
    }
    @Test void agrupaVariantesDeMayusculasAntesDeBloquearStock() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(10); prepararProducto(p); prepararGuardado();
        BoletaResponse r = servicio.crear(solicitud(List.of(new ItemRequest("floral-prueba", 2),
                new ItemRequest("FLORAL-PRUEBA", 3)), null), CORREO);
        assertEquals(5, p.getStock()); assertEquals(1, r.detalles().size());
        verify(productoRepository, times(1)).buscarParaActualizarStock(p.getId());
    }
    @Test void noExpiraReservaConPagoSinResolver() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 2, 10, 0);
        Boleta b = pedido("Pendiente de pago", producto(3)); b.setFechaExpiracion(ahora); prepararPedido(b);
        when(boletaRepository.tienePagoSinCancelar(9L)).thenReturn(true);
        assertFalse(servicio.expirarReserva(9L, ahora));
        verifyNoInteractions(productoRepository);
    }
}
