package com.almaanimal.api.pagos;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ConciliacionPagosTest {
    @Test void consultaSinCrearYContinuaAnteError() {
        var repo = mock(PagoPedidoRepository.class);
        var servicio = mock(PagoPedidoService.class);
        when(repo.pendientesConOrden(eq(0L), any(Pageable.class))).thenReturn(List.of(3L, 4L));
        doThrow(new IllegalStateException("demo")).when(servicio).reconciliarPendiente(3L);
        new ConciliacionPagos(repo, servicio).reconciliar();
        verify(servicio).reconciliarPendiente(3L);
        verify(servicio).reconciliarPendiente(4L);
        verifyNoMoreInteractions(servicio);
    }
    @Test void avisosDuplicadosSeAgrupan() {
        var repo = mock(PagoPedidoRepository.class);
        var servicio = mock(PagoPedidoService.class);
        var cola = new ConciliacionPagos(repo, servicio);
        org.junit.jupiter.api.Assertions.assertTrue(cola.avisar(3L));
        org.junit.jupiter.api.Assertions.assertTrue(cola.avisar(3L));
        cola.procesarAviso(); cola.procesarAviso();
        verify(servicio, times(1)).reconciliarPendiente(3L);
    }
    @Test void colaTieneCapacidadLimitada() {
        var cola = new ConciliacionPagos(mock(PagoPedidoRepository.class), mock(PagoPedidoService.class));
        for (long id = 1; id <= 100; id++) org.junit.jupiter.api.Assertions.assertTrue(cola.avisar(id));
        org.junit.jupiter.api.Assertions.assertFalse(cola.avisar(101L));
        org.junit.jupiter.api.Assertions.assertTrue(cola.avisar(1L));
        cola.procesarAviso();
        org.junit.jupiter.api.Assertions.assertTrue(cola.avisar(101L));
    }
    @Test void errorEnAvisoNoBloqueaSiguiente() {
        var servicio = mock(PagoPedidoService.class);
        var cola = new ConciliacionPagos(mock(PagoPedidoRepository.class), servicio);
        doThrow(new IllegalStateException("demo")).when(servicio).reconciliarPendiente(3L);
        cola.avisar(3L); cola.avisar(4L);
        cola.procesarAviso(); cola.procesarAviso();
        verify(servicio).reconciliarPendiente(3L);
        verify(servicio).reconciliarPendiente(4L);
    }
    @Test void sinPendientesNoConsultaMercadoPago() {
        var repo = mock(PagoPedidoRepository.class);
        var servicio = mock(PagoPedidoService.class);
        when(repo.pendientesConOrden(eq(0L), any(Pageable.class))).thenReturn(List.of());
        new ConciliacionPagos(repo, servicio).reconciliar();
        verifyNoInteractions(servicio);
    }
}
