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
    @Test void sinPendientesNoConsultaMercadoPago() {
        var repo = mock(PagoPedidoRepository.class);
        var servicio = mock(PagoPedidoService.class);
        when(repo.pendientesConOrden(eq(0L), any(Pageable.class))).thenReturn(List.of());
        new ConciliacionPagos(repo, servicio).reconciliar();
        verifyNoInteractions(servicio);
    }
}
