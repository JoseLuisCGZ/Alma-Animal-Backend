package com.almaanimal.api.pagos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@Profile("local & !prod")
@ConditionalOnProperty(name = "app.payments.mercadopago.orders-local-enabled", havingValue = "true")
public class ConciliacionPagos {
    private static final Logger LOG = LoggerFactory.getLogger(ConciliacionPagos.class);
    private final PagoPedidoRepository pagos;
    private final PagoPedidoService servicio;
    private long cursor = 0L;

    public ConciliacionPagos(PagoPedidoRepository pagos, PagoPedidoService servicio) {
        this.pagos = pagos;
        this.servicio = servicio;
    }

    // Lotes pequeños, sin superposición. El cursor evita que un error bloquee los demás pedidos.
    @Scheduled(initialDelay = 10000, fixedDelay = 15000)
    public void reconciliar() {
        var ids = pagos.pendientesConOrden(cursor, PageRequest.of(0, 10));
        if (ids.isEmpty()) { cursor = 0L; return; }
        for (Long id : ids) {
            cursor = id;
            try {
                servicio.reconciliarPendiente(id);
            } catch (RuntimeException ex) {
                // No registrar tokens, URLs de pago, ni cuerpos de respuestas externas.
                LOG.warn("No se pudo conciliar el pedido {} ({}); se reintentará.", id, ex.getClass().getSimpleName());
            }
        }
        if (ids.size() < 10) cursor = 0L;
    }
}
