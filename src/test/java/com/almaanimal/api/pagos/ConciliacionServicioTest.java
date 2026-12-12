package com.almaanimal.api.pagos;

import com.almaanimal.api.model.Boleta;
import com.almaanimal.api.repository.BoletaRepository;
import com.almaanimal.api.service.BoletaService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ConciliacionServicioTest {
    private static final String ID = "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";
    private final BigDecimal total = new BigDecimal("16980");
    private BoletaRepository pedidos;
    private PagoPedidoRepository pagos;
    private MercadoPagoPedidosApi api;
    private BoletaService boletas;
    private PagoPedidoService servicio;
    private Boleta pedido;
    private PagoPedido pago;

    @BeforeEach void preparar() {
        pedidos = mock(BoletaRepository.class);
        pagos = mock(PagoPedidoRepository.class);
        api = mock(MercadoPagoPedidosApi.class);
        boletas = mock(BoletaService.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(i -> new SimpleTransactionStatus());
        servicio = new PagoPedidoService(pedidos, pagos, boletas, api, manager);
        pedido = new Boleta(); pedido.setId(3L); pedido.setEstado("Pendiente de pago");
        pedido.setFechaExpiracion(LocalDateTime.now().plusMinutes(30));
        pedido.setTotal(total);
        pago = new PagoPedido(); pago.pedidoId = 3L; pago.ordenMp = ID;
        pago.total = total; pago.estado = "created"; pago.idempotencia = "clave-original";
        when(pedidos.buscarParaCambiarEstado(3L)).thenReturn(Optional.of(pedido));
        when(pagos.findById(3L)).thenReturn(Optional.of(pago));
    }
    @Test void confirmaUnaSolaVezSinCrearOrden() {
        when(api.consultar(pago, ID)).thenReturn(new MercadoPagoPedidosApi.Orden(ID, "processed", "accredited", total, null, true, false));
        servicio.reconciliarPendiente(3L);
        servicio.reconciliarPendiente(3L);
        assertEquals("Confirmado", pedido.getEstado());
        assertNull(pedido.getFechaExpiracion());
        assertEquals(total, pago.pagado);
        assertEquals("clave-original", pago.idempotencia);
        verify(api, times(1)).consultar(pago, ID);
        verify(api, never()).crear(any());
        verify(pedidos, times(1)).save(pedido);
        verifyNoInteractions(boletas);
    }
    @Test void sinOrdenNoReintentaCreacion() {
        pago.ordenMp = null;
        servicio.reconciliarPendiente(3L);
        verify(api, never()).crear(any());
        verify(api, never()).consultar(any(), any());
        verify(pagos, never()).saveAndFlush(any());
        assertEquals("Pendiente de pago", pedido.getEstado());
    }
    @Test void pendienteNoConfirmaNiLibera() {
        when(api.consultar(pago, ID)).thenReturn(new MercadoPagoPedidosApi.Orden(ID, "created", null, null, null, false, false));
        servicio.reconciliarPendiente(3L);
        assertEquals("Pendiente de pago", pedido.getEstado());
        assertNotNull(pedido.getFechaExpiracion());
        verify(pedidos, never()).save(any());
        verifyNoInteractions(boletas);
    }
}
