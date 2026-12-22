package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
@Profile("local & !prod")
@ConditionalOnProperty(name = "app.payments.mercadopago.orders-local-enabled", havingValue = "true")
public class MercadoPagoPedidosApi {
    private final RestClient api;
    private final String token, direccion, retornoBase;
    public MercadoPagoPedidosApi(@Value("${MERCADO_PAGO_ACCESS_TOKEN:}") String token,
                                 @Value("${server.address:}") String direccion,
                                 @Value("${app.payments.mercadopago.return-base-url:http://localhost:5173}") String retornoBase) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(20));
        api = RestClient.builder().baseUrl("https://api.mercadopago.com").requestFactory(factory).build();
        this.token = token.trim(); this.direccion = direccion;
        this.retornoBase = retornoBase.trim().replaceAll("/+$", "");
    }
    void verificarConfiguracion() {
        if (!("127.0.0.1".equals(direccion) || "::1".equals(direccion)))
            throw new BusinessException("Los pagos de prueba requieren localhost.", HttpStatus.FORBIDDEN);
        if (token.isBlank()) throw new BusinessException("Falta el Access Token de prueba.", HttpStatus.SERVICE_UNAVAILABLE);
    }
    Orden crear(PagoPedido p) {
        verificarConfiguracion();
        String monto = montoClp(p.total);
        String retorno = retornoBase + "/pago/" + p.pedidoId;

        var body = Map.of("type", "online", "processing_mode", "manual",
                "external_reference", p.referencia, "total_amount", monto,
                "expiration_time", "P1D", "items", List.of(Map.of(
                        "title", "Alma Animal - pedido de prueba " + p.pedidoId,
                        "unit_price", monto, "quantity", 1)),
                "config", Map.of("online", Map.of(
                        "success_url", retorno,
                        "failure_url", retorno,
                        "pending_url", retorno)));
        try {
            var n = api.post().uri("/v1/orders").headers(h -> h.setBearerAuth(token))
                    .header("X-Idempotency-Key", p.idempotencia).contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON).body(body).retrieve().body(JsonNode.class);
            return interpretar(n, p.referencia, p.total, null);
        } catch (RestClientException e) { throw remoto(e); }
    }
    Orden consultar(PagoPedido p, String id) {
        verificarConfiguracion();
        if (!idPrueba(id)) throw invalida("identificador no es de prueba");
        try {
            var n = api.get().uri("/v1/orders/{id}", id).headers(h -> h.setBearerAuth(token))
                    .accept(MediaType.APPLICATION_JSON).retrieve().body(JsonNode.class);
            Orden orden = interpretar(n, p.referencia, p.total, id);
            if (orden.acreditado()) return orden;
            // Una discrepancia ya observada no desaparece por una respuesta vacía posterior.
            if ("pagos_encontrados".equals(p.detalleEstado)) return enRevision(orden, "pagos_encontrados");
            // Consulta secundaria de solo lectura. Nunca acredita desde Payments API.
            if ("created".equals(orden.estado()) || orden.cancelado()
                    || "action_required".equals(orden.estado())) {
                try {
                    var resultado = api.get().uri(b -> b.path("/v1/payments/search")
                            .queryParam("external_reference", p.referencia)
                            .queryParam("sort", "date_created").queryParam("criteria", "desc")
                            .queryParam("limit", 1).build())
                            .headers(h -> h.setBearerAuth(token)).accept(MediaType.APPLICATION_JSON)
                            .retrieve().body(JsonNode.class);
                    return contrastarPagos(orden, resultado, p.referencia);
                } catch (RestClientException e) {
                    return enRevision(orden, "verificacion_no_disponible");
                }
            }
            return orden;
        } catch (RestClientException e) { throw remoto(e); }
    }

    static Orden contrastarPagos(Orden orden, JsonNode resultado, String referencia) {
        if (orden.acreditado()) return orden;
        if (resultado == null || !resultado.path("results").isArray()
                || !resultado.path("paging").path("total").isIntegralNumber())
            return enRevision(orden, "verificacion_no_disponible");
        JsonNode filas = resultado.path("results");
        long total = resultado.path("paging").path("total").asLong(-1);
        if (total < 0 || (total == 0 && !filas.isEmpty()) || (total > 0 && filas.isEmpty()))
            return enRevision(orden, "verificacion_no_disponible");
        for (JsonNode pago : filas) {
            if (!referencia.equals(pago.path("external_reference").asText()))
                return enRevision(orden, "verificacion_no_disponible");
        }
        // Incluso un intento rechazado requiere conciliar primero si la orden contradice Payments.
        return total > 0 ? enRevision(orden, "pagos_encontrados") : orden;
    }

    private static Orden enRevision(Orden orden, String motivo) {
        return new Orden(orden.id(), "revision", motivo, orden.pagado(), null, false, false);
    }

    Orden recuperar(PagoPedido p) {
        verificarConfiguracion();
        try {
            String desde = p.creadoUtc.minusDays(1).toInstant(ZoneOffset.UTC).toString();
            String hasta = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
            var n = api.get().uri(b -> b.path("/v1/orders").queryParam("begin_date", desde)
                            .queryParam("end_date", hasta).queryParam("external_reference", p.referencia).build())
                    .headers(h -> h.setBearerAuth(token)).accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(JsonNode.class);
            if (n == null || !n.path("data").isArray()) throw invalida("búsqueda sin lista de órdenes");
            String id = null;
            for (JsonNode fila : n.path("data")) {
                if (!p.referencia.equals(fila.path("external_reference").asText())) continue;
                if (id != null) throw invalida("más de una orden con la misma referencia");
                id = fila.path("id").asText();
            }
            return id == null ? null : consultar(p, id);
        } catch (RestClientException e) { throw remoto(e); }
    }
    Orden cancelar(PagoPedido p, String id) {
        verificarConfiguracion();
        if (!idPrueba(id)) throw invalida("identificador no es de prueba");
        String clave = UUID.nameUUIDFromBytes(("cancelar:" + p.idempotencia).getBytes(StandardCharsets.UTF_8)).toString();
        try {
            api.post().uri("/v1/orders/{id}/cancel", id).headers(h -> h.setBearerAuth(token))
                    .header("X-Idempotency-Key", clave).accept(MediaType.APPLICATION_JSON)
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {

            if (e.getStatusCode().value() != 409) throw remoto(e);
        } catch (RestClientException e) { throw remoto(e); }
        return consultar(p, id);
    }
    static Orden interpretar(JsonNode n, String referencia, BigDecimal total, String idEsperado) {
        if (n == null || !n.isObject()) throw invalida("respuesta vacía");
        String id = n.path("id").asText();
        if (!idPrueba(id) || (idEsperado != null && !idEsperado.equals(id)) ||
                !referencia.equals(n.path("external_reference").asText()) ||
                !"online".equals(n.path("type").asText()) || !"manual".equals(n.path("processing_mode").asText()) ||
                !"CLP".equals(n.path("currency").asText())) throw invalida("identidad, moneda o tipo no coinciden");
        BigDecimal monto = decimal(n.path("total_amount"));
        if (monto == null || monto.compareTo(total) != 0) throw invalida("total diferente al pedido");
        String estado = n.path("status").asText("");
        String detalle = n.path("status_detail").asText("");
        if (estado.isBlank() || estado.length() > 40 || detalle.length() > 100) throw invalida("estado inválido");
        JsonNode datoPagado = n.path("total_paid_amount");
        BigDecimal pagado = decimal(datoPagado);
        if (pagado != null && (pagado.signum() < 0 || pagado.compareTo(total) > 0)) throw invalida("monto pagado inválido");
        if ("created".equals(estado) && pagado != null && pagado.signum() != 0) throw invalida("orden creada con monto pagado");
        boolean acreditado = "processed".equals(estado) && "accredited".equals(detalle)
                && pagado != null && pagado.compareTo(total) == 0;
        if ("processed".equals(estado) && "accredited".equals(detalle) && !acreditado) throw invalida("acreditación sin monto completo");
        boolean cancelado = "canceled".equals(estado) && "canceled".equals(detalle)
                && (pagado != null ? pagado.signum() == 0 : datoPagado.isMissingNode() || datoPagado.isNull() || (datoPagado.isTextual() && datoPagado.asText().isBlank()));
        String url = null;
        if ("created".equals(estado)) {
            String candidato = n.path("checkout_url").asText("");
            if (!candidato.isBlank()) {
                if (!enlaceSeguro(candidato)) throw invalida("enlace de checkout inválido");
                url = candidato;
            }
        }
        return new Orden(id, estado, detalle.isBlank() ? null : detalle, pagado, url, acreditado, cancelado);
    }

    static String montoClp(BigDecimal total) {
        if (total == null || total.signum() <= 0 || total.stripTrailingZeros().scale() > 0)
            throw new BusinessException("El monto debe ser positivo y expresado en pesos chilenos enteros.", HttpStatus.CONFLICT);
        return total.toBigIntegerExact().toString();
    }
    private static BigDecimal decimal(JsonNode n) {
        try { return n.isNumber() || n.isTextual() ? new BigDecimal(n.asText().strip()) : null; }
        catch (NumberFormatException e) { return null; }
    }
    private static boolean idPrueba(String id) { return id != null && id.matches("ORDTST[A-Z0-9]{10,80}"); }
    private static boolean enlaceSeguro(String url) {
        try {
            URI u = URI.create(url);
            return url.length() <= 2048 && "https".equalsIgnoreCase(u.getScheme()) &&
                    "www.mercadopago.cl".equalsIgnoreCase(u.getHost()) && u.getRawUserInfo() == null &&
                    (u.getPort() == -1 || u.getPort() == 443) && u.getPath() != null && u.getPath().startsWith("/checkout/");
        } catch (IllegalArgumentException e) { return false; }
    }
    private static BusinessException invalida(String motivo) {
        return new BusinessException("Mercado Pago: " + motivo + ". No se confirma ni libera el pedido.", HttpStatus.BAD_GATEWAY);
    }
    private static BusinessException remoto(RestClientException e) {
        String detalle = e instanceof RestClientResponseException r ? " HTTP " + r.getStatusCode().value() : " sin respuesta válida";
        if (e instanceof RestClientResponseException r) {
            try {
                JsonNode n = new com.fasterxml.jackson.databind.ObjectMapper().readTree(r.getResponseBodyAsString());
                var permitidos = java.util.Set.of("property_value", "invalid_total_amount", "order_items_total_amount_mismatch",
                        "required_properties", "unsupported_properties", "invalid_idempotency_key_length",
                        "idempotency_key_already_used", "maximum_items", "empty_required_header");
                var codigos = new java.util.LinkedHashSet<String>();
                for (String campo : List.of("code", "error")) {
                    String codigo = n.path(campo).asText("");
                    if (permitidos.contains(codigo)) codigos.add(codigo);
                }
                for (JsonNode error : n.path("errors")) {
                    String codigo = error.path("code").asText("");
                    if (permitidos.contains(codigo)) codigos.add(codigo);
                }
                if (!codigos.isEmpty()) detalle += " (" + String.join(", ", codigos) + ")";
            } catch (Exception ignorado) { /* No exponer el cuerpo de la respuesta. */ }
        }
        return new BusinessException("Mercado Pago:" + detalle + ". Conservamos el intento; sincroniza el mismo pedido.", HttpStatus.BAD_GATEWAY);
    }
    record Orden(String id, String estado, String detalle, BigDecimal pagado, String url, boolean acreditado, boolean cancelado) {}
}

