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
    private static final String CLAVE = "5ec16f32-b3d4-4cd6-8a12-ff031cecc99a";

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
        Categoria c = new Categoria(); c.setGrupo("FLORAL");
        c.setNombre("Terapia floral");
        p.setCategoria(c);
        return p;
    }
    private BoletaRequest solicitud(List<ItemRequest> items, String cupon) {
        return new BoletaRequest("Cliente Demo", CORREO, null,
                "Región Metropolitana", "Santiago", "Dirección ficticia", items, cupon, CLAVE, true, CondicionesCompra.VERSION);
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
    private Producto productoConVariantes() {
        Producto p = producto(7); p.setTipoProducto("ACCESORIO"); p.getCategoria().setGrupo("ACCESORIOS");
        // Pruebas de la versión futura, no habilitan las ventas en ejecución real.
        org.springframework.test.util.ReflectionTestUtils.setField(servicio, "soloFloral", false);
        p.setVariantesBorrador(VariantesBorrador.validar(new VariantesBorrador.Config(true,false,
                List.of(new VariantesBorrador.Color("Azul","#345678"),new VariantesBorrador.Color("Negro","#222222")), List.of(),
                List.of(new VariantesBorrador.Item("Azul","",5,true),new VariantesBorrador.Item("Negro","",2,true)))));
        return p;
    }
    @Test void reservaDosColoresYConservaDetalle() {
        prepararUsuario(); prepararTarifa(); Producto p=productoConVariantes(); prepararProducto(p); prepararGuardado();
        String azul=InventarioVariantes.id("Azul",""), negro=InventarioVariantes.id("Negro","");
        var r=servicio.crear(solicitud(List.of(new ItemRequest(p.getId(),2,azul),new ItemRequest(p.getId(),1,negro)),null),CORREO);
        assertEquals(4,p.getStock()); assertEquals(2,r.detalles().size());
        assertTrue(r.detalles().stream().anyMatch(d->azul.equals(d.varianteId())&&"Azul".equals(d.varianteColor())&&d.cantidad()==2));
        assertTrue(r.detalles().stream().anyMatch(d->negro.equals(d.varianteId())&&"Negro".equals(d.varianteColor())&&d.cantidad()==1));
    }
    @Test void invitadoReservaVarianteConMismaLogica() {
        prepararTarifa(); Producto p=productoConVariantes(); prepararProducto(p); prepararGuardado();
        String negro=InventarioVariantes.id("Negro","");
        var r=servicio.crearInvitado(solicitud(List.of(new ItemRequest(p.getId(),2,negro)),null),new InvitadoService.Identidad(27L,CORREO));
        assertEquals(5,p.getStock()); assertEquals(negro,r.detalles().getFirst().varianteId());
        verifyNoInteractions(usuarioRepository);
    }
    @Test void noReservaVarianteAgotadaAunqueHayaOtrasUnidades() {
        prepararUsuario(); prepararTarifa(); Producto p=productoConVariantes(); prepararProducto(p);
        assertThrows(BusinessException.class,()->servicio.crear(solicitud(List.of(new ItemRequest(p.getId(),3,InventarioVariantes.id("Negro",""))),null),CORREO));
        assertEquals(7,p.getStock()); verify(boletaRepository,never()).save(any());
    }
    @Test void mismaClaveNoPermiteCambiarColor() {
        String azul=InventarioVariantes.id("Azul",""), negro=InventarioVariantes.id("Negro","");
        var r=solicitud(List.of(new ItemRequest("floral-prueba",1,negro)),null);
        Boleta existente=new Boleta(); existente.setId(42L); existente.setInvitadoId(27L);
        existente.setSolicitudHuella(BoletaService.huellaSolicitud(r,"",java.util.Map.of("floral-prueba|"+azul,1L)));
        when(boletaRepository.findByInvitadoIdAndSolicitudId(27L,CLAVE)).thenReturn(Optional.of(existente));
        assertThrows(BusinessException.class,()->servicio.crearInvitado(r,new InvitadoService.Identidad(27L,CORREO)));
        verifyNoInteractions(productoRepository,usuarioRepository,descuentoRepository,tarifaEnvioService);
    }
    @Test void lanzamientoRechazaAccesorioActivoRegistrado() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5);
        p.setTipoProducto("ACCESORIO"); p.getCategoria().setGrupo("ACCESORIOS"); prepararProducto(p);
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(1), CORREO));
        assertEquals(5,p.getStock()); verify(boletaRepository, never()).save(any());
    }
    @Test void lanzamientoRechazaOtrosProductosInvitado() {
        prepararTarifa(); Producto p = producto(5);
        p.setTipoProducto("ACCESORIO"); p.getCategoria().setGrupo("OTROS"); prepararProducto(p);
        assertThrows(BusinessException.class, () -> servicio.crearInvitado(solicitud(1), new InvitadoService.Identidad(27L,CORREO)));
        assertEquals(5,p.getStock()); verify(boletaRepository, never()).save(any());
    }
    @Test void lanzamientoRechazaFloralDeCategoriaIncompatible() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5);
        p.getCategoria().setGrupo("OTROS"); prepararProducto(p);
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(1), CORREO));
        assertEquals(5,p.getStock()); verify(boletaRepository, never()).save(any());
    }
    @Test void nuevaReservaSinAceptacionNoModificaStock() {
        prepararUsuario();
        var r = solicitud(1);
        var sinAceptar = new BoletaRequest(r.clienteNombre(), r.clienteCorreo(), r.clienteTelefono(),
                r.envioRegion(), r.envioComuna(), r.envioDireccion(), r.items(), r.cupon(), CLAVE, false, CondicionesCompra.VERSION);
        var ex = assertThrows(BusinessException.class, () -> servicio.crear(sinAceptar, CORREO));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(productoRepository, descuentoRepository, tarifaEnvioService);
        verify(boletaRepository, never()).save(any());
    }
    @Test void invitadoNoPuedeAceptarVersionAnterior() {
        var r = solicitud(1);
        var anterior = new BoletaRequest(r.clienteNombre(), r.clienteCorreo(), r.clienteTelefono(),
                r.envioRegion(), r.envioComuna(), r.envioDireccion(), r.items(), r.cupon(), CLAVE, true, "anterior");
        var ex = assertThrows(BusinessException.class, () -> servicio.crearInvitado(anterior,new InvitadoService.Identidad(27L,CORREO)));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(productoRepository, descuentoRepository, tarifaEnvioService);
        verify(boletaRepository, never()).save(any());
    }
    @Test void guardaVersionYFechaDesdeServidor() {
        prepararUsuario(); prepararTarifa(); Producto p=producto(5); prepararProducto(p); prepararGuardado();
        servicio.crear(solicitud(1), CORREO);
        var captor = org.mockito.ArgumentCaptor.forClass(Boleta.class);
        verify(boletaRepository).save(captor.capture());
        assertEquals(CondicionesCompra.VERSION, captor.getValue().getVersionCondiciones());
        assertNotNull(captor.getValue().getCondicionesAceptadasUtc());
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
    @Test void invitadoReservaConIdentidadSeparadaYCorreoVerificado() {
        prepararTarifa(); Producto p = producto(5); prepararProducto(p); prepararGuardado();
        var identidad = new InvitadoService.Identidad(27L, CORREO);
        BoletaResponse r = servicio.crearInvitado(solicitud(2), identidad);
        assertNull(r.usuarioId()); assertEquals(CORREO, r.clienteCorreo());
        assertEquals(3, p.getStock());
        assertEquals(0, new BigDecimal("23990").compareTo(r.total()));
        verify(boletaRepository).save(argThat(b -> b.getUsuario()==null && Long.valueOf(27L).equals(b.getInvitadoId())));
        verifyNoInteractions(usuarioRepository);
    }
    @Test void invitadoNoPuedeUsarCorreoAjeno() {
        assertThrows(BusinessException.class, () -> servicio.crearInvitado(solicitud(1),
                new InvitadoService.Identidad(27L, "otro@example.com")));
        verifyNoInteractions(boletaRepository, productoRepository, usuarioRepository);
    }
    @Test void invitadoSoloUnaReservaPendiente() {
        prepararTarifa();
        when(boletaRepository.countByInvitadoIdAndEstado(27L, "Pendiente de pago")).thenReturn(1L);
        assertThrows(BusinessException.class, () -> servicio.crearInvitado(solicitud(1),
                new InvitadoService.Identidad(27L, CORREO)));
        verifyNoInteractions(productoRepository, usuarioRepository);
        verify(boletaRepository, never()).save(any());
    }
    @Test void invitadoNoPuedeUsarCuponLimitadoPorCliente() {
        Descuento d = new Descuento(); d.setCodigo("ALMA10"); d.setPorcentaje(10); d.setLimiteCliente(1);
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        assertThrows(BusinessException.class, () -> servicio.crearInvitado(
                solicitud(List.of(new ItemRequest("floral-prueba",1)), "ALMA10"),
                new InvitadoService.Identidad(27L, CORREO)));
        verifyNoInteractions(productoRepository, usuarioRepository);
        verify(boletaRepository, never()).save(any());
    }
    @Test void invitadoRecuperaSoloPorSuIdentidad() {
        when(boletaRepository.findByInvitadoIdAndSolicitudId(27L, CLAVE)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> servicio.recuperarSolicitudInvitado(CLAVE,
                new InvitadoService.Identidad(27L, CORREO)));
        verify(boletaRepository).findByInvitadoIdAndSolicitudId(27L, CLAVE);
        verifyNoInteractions(usuarioRepository);
    }
    @Test void invitadoReintentaSinReservarOtraVez() {
        BoletaRequest r = solicitud(1);
        Boleta existente = new Boleta(); existente.setId(42L); existente.setInvitadoId(27L);
        existente.setSolicitudHuella(BoletaService.huellaSolicitud(r, "", java.util.Map.of("floral-prueba",1L)));
        when(boletaRepository.findByInvitadoIdAndSolicitudId(27L, CLAVE)).thenReturn(Optional.of(existente));
        assertEquals(42L, servicio.crearInvitado(r, new InvitadoService.Identidad(27L,CORREO)).id());
        verifyNoInteractions(productoRepository, usuarioRepository, descuentoRepository, tarifaEnvioService);
        verify(boletaRepository, never()).save(any());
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
        prepararUsuario();
        when(descuentoRepository.findByCodigo("AQUA10")).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> servicio.crear(
                solicitud(List.of(new ItemRequest("floral-prueba", 1)), "AQUA10"), CORREO));
        verify(boletaRepository, never()).save(any());
        verifyNoInteractions(productoRepository);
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
        prepararUsuario();
        Descuento d = new Descuento(); d.setActivo(false); d.setPorcentaje(10);
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        assertThrows(BusinessException.class, () -> servicio.crear(
                solicitud(List.of(new ItemRequest("floral-prueba", 1)), "ALMA10"), CORREO));
        verify(boletaRepository, never()).save(any());
        verifyNoInteractions(productoRepository);
    }
    @Test void rechazaCuponVencido() {
        prepararUsuario();
        Descuento d = new Descuento(); d.setPorcentaje(10); d.setFechaFin(LocalDateTime.of(2000, 1, 1, 0, 0));
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        assertThrows(BusinessException.class, () -> servicio.crear(
                solicitud(List.of(new ItemRequest("floral-prueba", 1)), "ALMA10"), CORREO));
        verify(boletaRepository, never()).save(any());
        verifyNoInteractions(productoRepository);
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
        verify(boletaRepository, never()).save(any()); verifyNoInteractions(productoRepository);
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
    @Test void rechazaSolicitudSinClave() {
        BoletaRequest r = new BoletaRequest("Demo", CORREO, null, "Metropolitana", "Santiago", "Demo",
                List.of(new ItemRequest("floral-prueba", 1)), null, null);
        BusinessException ex = assertThrows(BusinessException.class, () -> servicio.crear(r, CORREO));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(usuarioRepository, boletaRepository, productoRepository, descuentoRepository, tarifaEnvioService);
    }
    @Test void reintentoDevuelvePedidoSinReservarNiConsultarCuponOtraVez() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); prepararProducto(p); prepararGuardado();
        Descuento d = new Descuento(); d.setCodigo("ALMA10"); d.setPorcentaje(10);
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        BoletaRequest r = solicitud(List.of(new ItemRequest(p.getId(), 2)), "alma10");
        BoletaResponse primero = servicio.crear(r, CORREO);
        var cap = org.mockito.ArgumentCaptor.forClass(Boleta.class);
        verify(boletaRepository).save(cap.capture());
        Boleta guardado = cap.getValue(); guardado.setId(42L);
        assertEquals(CLAVE, guardado.getSolicitudId());
        assertEquals(64, guardado.getSolicitudHuella().length());
        when(boletaRepository.findByUsuarioIdAndSolicitudId(1L, CLAVE)).thenReturn(Optional.of(guardado));
        BoletaResponse segundo = servicio.crear(r, CORREO);
        assertEquals(42L, segundo.id()); assertEquals(primero.total(), segundo.total());
        assertEquals(3, p.getStock());
        verify(productoRepository, times(1)).buscarParaActualizarStock(p.getId());
        verify(descuentoRepository, times(1)).findByCodigo("ALMA10");
        verify(boletaRepository, times(1)).countByUsuarioIdAndEstado(1L, "Pendiente de pago");
        verify(boletaRepository, times(1)).save(any());
    }
    @Test void mismaClaveConOtrasCantidadesSeRechazaSinTocarInventario() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); prepararProducto(p); prepararGuardado();
        servicio.crear(solicitud(1), CORREO);
        var cap = org.mockito.ArgumentCaptor.forClass(Boleta.class);
        verify(boletaRepository).save(cap.capture());
        when(boletaRepository.findByUsuarioIdAndSolicitudId(1L, CLAVE)).thenReturn(Optional.of(cap.getValue()));
        BusinessException ex = assertThrows(BusinessException.class, () -> servicio.crear(solicitud(2), CORREO));
        assertEquals(org.springframework.http.HttpStatus.CONFLICT, ex.getStatus());
        assertEquals(4, p.getStock());
        verify(productoRepository, times(1)).buscarParaActualizarStock(p.getId());
        verify(boletaRepository, times(1)).save(any());
    }
    @Test void recuperacionSoloConsultaPedidoDeLaCuentaAutenticada() {
        Boleta existente = pedido("Pendiente de pago", producto(3));
        when(usuarioRepository.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(usuario()));
        when(boletaRepository.findByUsuarioIdAndSolicitudId(1L, CLAVE)).thenReturn(Optional.of(existente));
        assertEquals(9L, servicio.recuperarSolicitud(CLAVE, CORREO).id());
        verify(boletaRepository, never()).save(any()); verifyNoInteractions(productoRepository, tarifaEnvioService, descuentoRepository);
    }
    @Test void recuperacionNoExponePedidoDeOtraCuenta() {
        Usuario otro = usuario(); otro.setId(77L);
        when(usuarioRepository.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(otro));
        when(boletaRepository.findByUsuarioIdAndSolicitudId(77L, CLAVE)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> servicio.recuperarSolicitud(CLAVE, CORREO));
        verify(boletaRepository).findByUsuarioIdAndSolicitudId(77L, CLAVE);
        verify(boletaRepository, never()).save(any());
    }
    @Test void huellaAgrupaProductosYDetectaCambioDeDireccion() {
        BoletaRequest r = solicitud(2);
        var cantidades = new java.util.TreeMap<String, Long>(); cantidades.put("floral-prueba", 2L);
        BoletaRequest otra = new BoletaRequest(r.clienteNombre(), r.clienteCorreo(), r.clienteTelefono(),
                r.envioRegion(), r.envioComuna(), "Otra dirección", r.items(), r.cupon(), CLAVE);
        assertNotEquals(BoletaService.huellaSolicitud(r, "", cantidades), BoletaService.huellaSolicitud(otra, "", cantidades));
        assertEquals(BoletaService.huellaSolicitud(r, "", cantidades), BoletaService.huellaSolicitud(r, "", cantidades));
    }
    @Test void cuponAgotadoNoReservaStock() {
        prepararUsuario();
        Descuento d = new Descuento(); d.setCodigo("ALMA10"); d.setPorcentaje(10); d.setLimiteTotal(1);
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        when(boletaRepository.countByCuponAndEstadoNot("ALMA10", "Cancelado")).thenReturn(1L);
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(List.of(new ItemRequest("floral-prueba", 1)), "ALMA10"), CORREO));
        verifyNoInteractions(productoRepository, tarifaEnvioService);
        verify(boletaRepository, never()).save(any());
    }
    @Test void cuponLimitaUsosPorCuenta() {
        prepararUsuario();
        Descuento d = new Descuento(); d.setCodigo("ALMA10"); d.setPorcentaje(10); d.setLimiteCliente(1);
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        when(boletaRepository.countByCuponAndUsuarioIdAndEstadoNot("ALMA10", 1L, "Cancelado")).thenReturn(1L);
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(List.of(new ItemRequest("floral-prueba", 1)), "ALMA10"), CORREO));
        verifyNoInteractions(productoRepository, tarifaEnvioService);
    }
    @Test void cuponMinimoNoIncluyeDespacho() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); prepararProducto(p);
        Descuento d = new Descuento(); d.setCodigo("ALMA10"); d.setPorcentaje(10); d.setCompraMinima(new BigDecimal("12000"));
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        assertThrows(BusinessException.class, () -> servicio.crear(solicitud(List.of(new ItemRequest(p.getId(), 1)), "ALMA10"), CORREO));
        assertEquals(5, p.getStock()); verify(boletaRepository, never()).save(any());
    }
    @Test void cuponAdmiteUsoDisponibleYMinimoExacto() {
        prepararUsuario(); prepararTarifa(); Producto p = producto(5); prepararProducto(p); prepararGuardado();
        Descuento d = new Descuento(); d.setCodigo("ALMA10"); d.setPorcentaje(10); d.setLimiteTotal(2); d.setLimiteCliente(1);
        d.setCompraMinima(new BigDecimal("10000"));
        when(descuentoRepository.findByCodigo("ALMA10")).thenReturn(Optional.of(d));
        when(boletaRepository.countByCuponAndEstadoNot("ALMA10", "Cancelado")).thenReturn(1L);
        BoletaResponse r = servicio.crear(solicitud(List.of(new ItemRequest(p.getId(), 1)), "ALMA10"), CORREO);
        assertEquals(0, new BigDecimal("12990").compareTo(r.total())); assertEquals(4, p.getStock());
        var orden = inOrder(descuentoRepository, boletaRepository, productoRepository);
        orden.verify(descuentoRepository).findByCodigo("ALMA10");
        orden.verify(boletaRepository).countByCuponAndEstadoNot("ALMA10", "Cancelado");
        orden.verify(boletaRepository).countByCuponAndUsuarioIdAndEstadoNot("ALMA10", 1L, "Cancelado");
        orden.verify(productoRepository).buscarParaActualizarStock(p.getId());
    }
    @Test void noExpiraReservaConPagoSinResolver() {
        LocalDateTime ahora = LocalDateTime.of(2026, 12, 2, 10, 0);
        Boleta b = pedido("Pendiente de pago", producto(3)); b.setFechaExpiracion(ahora); prepararPedido(b);
        when(boletaRepository.tienePagoSinCancelar(9L)).thenReturn(true);
        assertFalse(servicio.expirarReserva(9L, ahora));
        verifyNoInteractions(productoRepository);
    }
}
