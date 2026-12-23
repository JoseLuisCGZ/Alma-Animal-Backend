package com.almaanimal.api.pagos;

import java.net.URI;

/** Validación preparatoria, sin tráfico remoto y sin activar el perfil productivo. */
public final class ConfiguracionMercadoPagoProduccion {
    private ConfiguracionMercadoPagoProduccion() {}

    public static void validar(String token, String firma, String titular, String retorno) {
        if (token == null || token.isBlank() || token.startsWith("TEST-") || !token.equals(token.trim()))
            throw new IllegalArgumentException("Falta una credencial productiva válida (no usar credenciales de prueba)");
        if (firma == null || firma.isBlank() || !firma.equals(firma.trim()))
            throw new IllegalArgumentException("Falta la firma del webhook productivo");
        if (titular == null || !titular.matches("[0-9]{1,30}"))
            throw new IllegalArgumentException("Falta el identificador de la cuenta comercial de Mercado Pago");
        URI url;
        try { url = URI.create(retorno == null ? "" : retorno); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("URL de retorno inválida"); }
        if (!"https".equalsIgnoreCase(url.getScheme()) || !"almaanimal.cl".equalsIgnoreCase(url.getHost())
                || url.getRawUserInfo() != null || (url.getPort() != -1 && url.getPort() != 443)
                || url.getRawQuery() != null || url.getRawFragment() != null
                || !("".equals(url.getRawPath()) || "/".equals(url.getRawPath())))
            throw new IllegalArgumentException("El retorno debe ser https://almaanimal.cl");
    }
}
