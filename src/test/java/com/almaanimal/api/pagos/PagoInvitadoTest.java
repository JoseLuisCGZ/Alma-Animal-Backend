package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.Boleta;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.BoletaRepository;
import com.almaanimal.api.service.BoletaService;
import com.almaanimal.api.service.InvitadoService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PagoInvitadoTest {
    private final BoletaRepository pedidos=mock(BoletaRepository.class);
    private final PagoPedidoRepository pagos=mock(PagoPedidoRepository.class);
    private final BoletaService boletas=mock(BoletaService.class);
    private final MercadoPagoPedidosApi api=mock(MercadoPagoPedidosApi.class);
    private final InvitadoService invitados=mock(InvitadoService.class);
    private final PlatformTransactionManager tm=mock(PlatformTransactionManager.class);
    private final PagoPedidoService servicio=new PagoPedidoService(pedidos,pagos,boletas,api,tm);
    private final Boleta pedido=new Boleta();
    private final PagoPedido pago=new PagoPedido();
    private static final String TOKEN="token-de-prueba";
    @BeforeEach void preparar() {
        when(tm.getTransaction(any())).thenAnswer(i->new SimpleTransactionStatus());
        pedido.setId(3L); pedido.setInvitadoId(27L); pedido.setEstado("Pendiente de pago");
        pedido.setTotal(new BigDecimal("16980"));
        pedido.setFechaExpiracion(LocalDateTime.now(ZoneId.of("America/Santiago")).plusMinutes(30));
        pago.pedidoId=3L; pago.ordenMp="ORDTST123456789012"; pago.total=pedido.getTotal();
        pago.estado="created"; pago.checkoutUrl="https://www.mercadopago.cl/checkout/demo";
        pago.idempotencia="original";
    }
    private void identidad(long id) { when(invitados.bloquearSesion(TOKEN)).thenReturn(new InvitadoService.Identidad(id,"demo@example.com")); }
    private void existe() { when(pedidos.buscarParaCambiarEstado(3L)).thenReturn(Optional.of(pedido)); }
    @Test void consultaPropiaConSesionValida() {
        identidad(27L); existe(); when(pagos.findById(3L)).thenReturn(Optional.of(pago));
        assertEquals(pago.checkoutUrl,servicio.estadoInvitado(3L,TOKEN,invitados).checkoutUrl());
        verifyNoInteractions(api,boletas);
    }
    @Test void noPuedeConsultarPedidoAjeno() {
        identidad(28L); existe();
        assertThrows(ResourceNotFoundException.class,()->servicio.estadoInvitado(3L,TOKEN,invitados));
        verifyNoInteractions(pagos,api,boletas);
    }
    @Test void noPuedeIniciarNiCancelarPedidoAjeno() {
        identidad(28L); existe();
        assertThrows(ResourceNotFoundException.class,()->servicio.iniciarInvitado(3L,TOKEN,invitados));
        assertThrows(ResourceNotFoundException.class,()->servicio.cancelarInvitado(3L,TOKEN,invitados));
        assertThrows(ResourceNotFoundException.class,()->servicio.sincronizarInvitado(3L,TOKEN,invitados));
        verifyNoInteractions(pagos,boletas); verify(api,never()).crear(any()); verify(api,never()).cancelar(any(),any());
    }
    @Test void sesionVencidaNoConsultaPedido() {
        when(invitados.bloquearSesion(TOKEN)).thenThrow(new BusinessException("Sesión vencida",HttpStatus.UNAUTHORIZED));
        assertThrows(BusinessException.class,()->servicio.estadoInvitado(3L,TOKEN,invitados));
        verifyNoInteractions(pedidos,pagos,api,boletas);
    }
    @Test void correoIgualNoAutorizaCuentaRegistrada() {
        identidad(27L); existe(); pedido.setInvitadoId(null);
        Usuario u=new Usuario();u.setCorreo("demo@example.com");pedido.setUsuario(u);
        assertThrows(ResourceNotFoundException.class,()->servicio.estadoInvitado(3L,TOKEN,invitados));
        verifyNoInteractions(pagos,api,boletas);
    }
    @Test void sincronizaSinCrearOtroPago() {
        identidad(27L); existe(); when(pagos.findById(3L)).thenReturn(Optional.of(pago));
        when(api.consultar(pago,pago.ordenMp)).thenReturn(new MercadoPagoPedidosApi.Orden(pago.ordenMp,"processed","accredited",pago.total,null,true,false));
        assertTrue(servicio.sincronizarInvitado(3L,TOKEN,invitados).acreditado());
        assertEquals("Confirmado",pedido.getEstado()); assertEquals("original",pago.idempotencia);
        verify(api,never()).crear(any());
    }
    @Test void iniciarRevalidaSesionAntesDeConsultarProveedor() {
        identidad(27L); existe(); when(pagos.existsById(3L)).thenReturn(true);
        when(invitados.bloquearSesion(TOKEN)).thenReturn(new InvitadoService.Identidad(27L,"demo@example.com"))
                .thenThrow(new BusinessException("Sesión vencida",HttpStatus.UNAUTHORIZED));
        assertThrows(BusinessException.class,()->servicio.iniciarInvitado(3L,TOKEN,invitados));
        verify(invitados,times(2)).bloquearSesion(TOKEN);
        verify(pagos,never()).findById(any()); verify(api,never()).crear(any()); verify(api,never()).consultar(any(),any());
    }
}
