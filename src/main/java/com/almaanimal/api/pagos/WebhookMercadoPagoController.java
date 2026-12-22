package com.almaanimal.api.pagos;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.Collections;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local & !prod")
@ConditionalOnProperty(name = {"app.payments.mercadopago.orders-local-enabled",
        "app.payments.mercadopago.webhook-local-enabled"}, havingValue = "true")
public class WebhookMercadoPagoController {
    private final PagoPedidoRepository pagos;
    private final ConciliacionPagos conciliacion;
    private final String secreto;

    public WebhookMercadoPagoController(PagoPedidoRepository pagos, ConciliacionPagos conciliacion,
            @Value("${MERCADO_PAGO_WEBHOOK_SECRET:}") String secreto) {
        if (secreto == null || secreto.isBlank()) throw new IllegalArgumentException("Falta la firma secreta de Webhooks");
        this.pagos = pagos; this.conciliacion = conciliacion; this.secreto = secreto.trim();
    }

    // El cuerpo no se interpreta: ni estado, ni monto, ni referencia vienen de una fuente confiable.
    @PostMapping(path = "/api/v1/pagos/mercadopago/webhook", consumes = "application/json")
    public ResponseEntity<Void> recibir(HttpServletRequest req) {
        String id = parametro(req, "data.id");
        String tipo = parametro(req, "type");
        if (!"order".equals(tipo) || !FirmaWebhookMercadoPago.valida(secreto, id,
                encabezado(req, "x-request-id"), encabezado(req, "x-signature"), Instant.now())) {
            return respuesta(401);
        }
        // Solo identificadores ya asociados a un pedido local pendiente. Los intentos sin ID
        // se recuperan por referencia en la conciliación periódica, nunca a partir del cuerpo.
        var pedido = pagos.pedidoPendientePorOrden(id);
        if (pedido.isPresent() && !conciliacion.avisar(pedido.get())) return respuesta(503);
        return respuesta(200);
    }
    private static String parametro(HttpServletRequest req, String nombre) {
        String[] valores = req.getParameterValues(nombre);
        return valores != null && valores.length == 1 ? valores[0] : null;
    }
    private static String encabezado(HttpServletRequest req, String nombre) {
        var valores = Collections.list(req.getHeaders(nombre));
        return valores.size() == 1 ? valores.getFirst() : null;
    }
    private static ResponseEntity<Void> respuesta(int estado) {
        return ResponseEntity.status(estado).cacheControl(CacheControl.noStore()).build();
    }
}
