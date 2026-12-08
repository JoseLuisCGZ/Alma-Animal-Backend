package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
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

/** Diagnóstico local: no crea pedidos de Alma Animal ni modifica inventario. */
@Service
@Profile("local & !prod")
@ConditionalOnProperty(name = "app.payments.mercadopago.local-test-enabled", havingValue = "true")
public class MercadoPagoPruebaService {
    private static final String PREFIJO = "alma-animal-demo-";
    private static final BigDecimal MONTO = new BigDecimal("1000");
    private final RestClient api;
    private final String token;
    private final String direccionServidor;

    @Autowired
    public MercadoPagoPruebaService(@Value("${MERCADO_PAGO_ACCESS_TOKEN:}") String token,
            @Value("${server.address:}") String direccionServidor) {
        this(construirCliente(), token, direccionServidor);
    }

    MercadoPagoPruebaService(RestClient api, String token, String direccionServidor) {
        this.api = api;
        this.token = token.trim();
        this.direccionServidor = direccionServidor;
    }

    private static RestClient construirCliente() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(20));
        return RestClient.builder().baseUrl("https://api.mercadopago.com")
                .requestFactory(factory).build();
    }

    private void verificarConfiguracion() {
        if (!"127.0.0.1".equals(direccionServidor) && !"::1".equals(direccionServidor)) {
            throw new BusinessException("El diagnóstico requiere un servidor limitado a localhost.", HttpStatus.FORBIDDEN);
        }
        if (token.isBlank()) {
            throw new BusinessException("Falta el Access Token de prueba en la configuración privada.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public OrdenPrueba crear(UUID intento) {
        verificarConfiguracion();
        if (intento == null) throw new BusinessException("Identificador de intento requerido.", HttpStatus.BAD_REQUEST);
        String referencia = PREFIJO + intento;
        Map<String, Object> body = Map.of(
                "type", "online", "processing_mode", "manual",
                "external_reference", referencia, "total_amount", "1000",
                "expiration_time", "P1D",
                "items", List.of(Map.of("title", "Alma Animal - prueba academica",
                        "unit_price", "1000", "quantity", 1)));
        try {
            JsonNode respuesta = api.post().uri("/v1/orders")
                    .headers(h -> h.setBearerAuth(token))
                    .header("X-Idempotency-Key", intento.toString())
                    .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(JsonNode.class);
            return validar(respuesta, referencia, null, true);
        } catch (RestClientException e) { throw errorRemoto(e); }
    }

    public OrdenPrueba consultar(String id) {
        verificarConfiguracion();
        if (!idPrueba(id)) throw new BusinessException("Solo se permiten identificadores de órdenes de prueba.", HttpStatus.BAD_REQUEST);
        try {
            JsonNode respuesta = api.get().uri("/v1/orders/{id}", id)
                    .headers(h -> h.setBearerAuth(token)).accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(JsonNode.class);
            return validar(respuesta, null, id, false);
        } catch (RestClientException e) { throw errorRemoto(e); }
    }

    private static boolean idPrueba(String id) {
        // Fallo cerrado: no devolver enlaces para órdenes que no tengan el prefijo de prueba documentado.
        return id != null && id.matches("ORDTST[A-Z0-9]{10,80}");
    }

    private static OrdenPrueba validar(JsonNode n, String referenciaEsperada, String idEsperado, boolean creacion) {
        if (n == null || !n.isObject()) throw respuestaInvalida("JSON de respuesta ausente o no es un objeto");
        String id = n.path("id").asText();
        String referencia = n.path("external_reference").asText();
        if (!idPrueba(id)) throw new BusinessException("La respuesta no identifica una orden de prueba. Revisa las credenciales; no abras ningún checkout.", HttpStatus.BAD_GATEWAY);
        if (idEsperado != null && !idEsperado.equals(id)) throw respuestaInvalida("id no coincide");
        if (!referencia.startsWith(PREFIJO) || (referenciaEsperada != null && !referenciaEsperada.equals(referencia)))
            throw respuestaInvalida("external_reference ausente o diferente");
        if (!"CLP".equals(n.path("currency").asText()))
            throw respuestaInvalida(n.hasNonNull("currency") ? "currency distinta de CLP" : "currency ausente o nula");
        if (!"online".equals(n.path("type").asText())) throw respuestaInvalida("type ausente o distinto de online");
        if (!"manual".equals(n.path("processing_mode").asText())) throw respuestaInvalida("processing_mode ausente o distinto de manual");
        BigDecimal monto = decimal(n, "total_amount");
        if (monto.compareTo(MONTO) != 0) throw respuestaInvalida("total_amount no coincide con 1000");
        String estado = n.path("status").asText("");
        if (estado.isBlank()) throw respuestaInvalida("status ausente o vacio");
        boolean creada = "created".equals(estado);
        String detalle = n.path("status_detail").asText("");
        if (detalle.isBlank()) {
            if (!creada) throw respuestaInvalida("status_detail ausente o vacio");
            detalle = null; // No inventar un detalle que el proveedor omitió.
        }
        BigDecimal pagado = parsearMontoPagado(n, creada);
        if (pagado != null) {
            if (pagado.signum() < 0 || pagado.compareTo(MONTO) > 0)
                throw respuestaInvalida("total_paid_amount fuera del rango esperado");
            if (creada && pagado.signum() != 0)
                throw respuestaInvalida("orden created con monto pagado distinto de cero");
        }
        String enlace = null;
        if (creada) {
            String candidato = n.path("checkout_url").asText("");
            if (!candidato.isBlank()) {
                if (!enlaceSeguro(candidato)) throw respuestaInvalida("checkout_url no cumple las restricciones de URL");
                enlace = candidato;
            } else if (creacion) {
                throw respuestaInvalida("checkout_url ausente o vacia");
            }
        }
        boolean acreditado = "processed".equals(estado) && "accredited".equals(detalle)
                && pagado != null && pagado.compareTo(MONTO) == 0;
        return new OrdenPrueba(id, referencia, monto, pagado, "CLP", estado, detalle, enlace, acreditado);
    }

    // En una orden creada, un monto desconocido no constituye evidencia de pago.
    // En cualquier otro estado se exige un decimal válido: fallo cerrado.
    private static BigDecimal parsearMontoPagado(JsonNode n, boolean creada) {
        JsonNode campo = n.path("total_paid_amount");
        try {
            if (!campo.isNumber() && !campo.isTextual()) throw new NumberFormatException();
            return new BigDecimal(campo.asText().strip());
        } catch (NumberFormatException e) {
            if (creada) return null;
            throw respuestaInvalida("total_paid_amount ausente o no numerico");
        }
    }

    private static BigDecimal decimal(JsonNode n, String campo) {
        try { return new BigDecimal(n.path(campo).asText()); }
        catch (NumberFormatException e) { throw respuestaInvalida(campo + " ausente o no numerico"); }
    }

    private static boolean enlaceSeguro(String enlace) {
        try {
            URI u = URI.create(enlace);
            return "https".equalsIgnoreCase(u.getScheme()) && "www.mercadopago.cl".equalsIgnoreCase(u.getHost())
                    && u.getRawUserInfo() == null && (u.getPort() == -1 || u.getPort() == 443)
                    && u.getPath() != null && u.getPath().startsWith("/checkout/");
        } catch (IllegalArgumentException e) { return false; }
    }

    private static BusinessException respuestaInvalida(String motivo) {
        return new BusinessException("Respuesta inesperada de Mercado Pago: " + motivo + ". No se confirma ningún pago.", HttpStatus.BAD_GATEWAY);
    }

    private static BusinessException errorRemoto(RestClientException e) {
        // No devolver cuerpos de error externos, cabeceras, credenciales ni excepciones de bajo nivel.
        String detalle = e instanceof RestClientResponseException http
                ? " HTTP " + http.getStatusCode().value() + "." : " Sin respuesta válida.";
        return new BusinessException("Mercado Pago no pudo completar la consulta." + detalle
                + " Si estabas creando una orden, conserva el mismo UUID al reintentar.", HttpStatus.BAD_GATEWAY);
    }

    public record OrdenPrueba(String id, String referencia, BigDecimal total, BigDecimal pagado,
            String moneda, String estado, String detalleEstado, String checkoutUrl, boolean acreditado) {}
}
