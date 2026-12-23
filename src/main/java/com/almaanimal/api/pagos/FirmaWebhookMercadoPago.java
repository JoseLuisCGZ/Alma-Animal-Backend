package com.almaanimal.api.pagos;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class FirmaWebhookMercadoPago {
    private FirmaWebhookMercadoPago() {}

    static boolean valida(String secreto, String id, String requestId, String firma, Instant ahora) {
        return valida(secreto, id, requestId, firma, ahora, EntornoMercadoPago.PRUEBA);
    }

    // Preparado para validar firmas de un entorno explícito, sin abrir rutas productivas.
    static boolean valida(String secreto, String id, String requestId, String firma, Instant ahora,
            EntornoMercadoPago entorno) {
        if (secreto == null || secreto.isBlank() || entorno == null || !entorno.idValido(id)
                || requestId == null || !requestId.matches("[A-Za-z0-9_-]{1,128}")
                || firma == null || firma.length() > 256 || ahora == null) return false;
        String ts = null, v1 = null;
        for (String parte : firma.split(",", -1)) {
            String[] par = parte.trim().split("=", 2);
            if (par.length != 2) return false;
            switch (par[0].trim()) {
                case "ts" -> { if (ts != null) return false; ts = par[1].trim(); }
                case "v1" -> { if (v1 != null) return false; v1 = par[1].trim(); }
                default -> { return false; }
            }
        }
        if (ts == null || !ts.matches("(?:[0-9]{10}|[0-9]{13})")
                || v1 == null || !v1.matches("[0-9a-fA-F]{64}")) return false;
        long marca = Long.parseLong(ts);
        long segundos = ts.length() == 13 ? marca / 1000 : marca;
        if (Math.abs(ahora.getEpochSecond() - segundos) > 300) return false;
        // El SDK actual conserva las mayúsculas de data.id en el manifest.
        String manifest = "id:" + id + ";request-id:" + requestId + ";ts:" + ts + ";";
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] esperado = mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(esperado, HexFormat.of().parseHex(v1));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC no disponible", ex);
        }
    }
}
