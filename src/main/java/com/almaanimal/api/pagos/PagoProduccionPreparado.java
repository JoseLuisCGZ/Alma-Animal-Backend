package com.almaanimal.api.pagos;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Construye el cuerpo de una futura orden comercial; no llama a Mercado Pago. */
final class PagoProduccionPreparado {
    private PagoProduccionPreparado() {}
    static Map<String,Object> cuerpo(Long pedidoId, String referencia, BigDecimal total, String correo) {
        if (pedidoId == null || pedidoId <= 0 || referencia == null || !referencia.matches("[A-Za-z0-9_-]{1,64}")
                || correo == null || correo.isBlank() || correo.length() > 100)
            throw new IllegalArgumentException("Datos de la orden incompletos");
        String monto = MercadoPagoPedidosApi.montoClp(total);
        String retorno = "https://almaanimal.cl/pago/" + pedidoId;
        return Map.of("type", "online", "processing_mode", "manual", "external_reference", referencia,
                "total_amount", monto, "payer", Map.of("email", correo),
                "items", List.of(Map.of("title", "Alma Animal - pedido " + pedidoId, "unit_price", monto, "quantity", 1)),
                "config", Map.of("online", Map.of("success_url", retorno, "failure_url", retorno, "pending_url", retorno)));
    }
}
