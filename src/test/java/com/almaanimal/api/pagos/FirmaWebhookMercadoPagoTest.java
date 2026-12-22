package com.almaanimal.api.pagos;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FirmaWebhookMercadoPagoTest {
    static final String SECRETO = "clave-ficticia-solo-prueba";
    static final String ID = "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";
    static final String REQUEST = "solicitud-demo-123";
    static String firmar(String ts) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "ts=" + ts + ",v1=" + HexFormat.of().formatHex(mac.doFinal(
                ("id:" + ID + ";request-id:" + REQUEST + ";ts:" + ts + ";").getBytes(StandardCharsets.UTF_8)));
    }
    @Test void aceptaVectorIndependienteYConservaMayusculas() {
        assertTrue(FirmaWebhookMercadoPago.valida(SECRETO, ID, REQUEST,
                "ts=1760000000,v1=5d2873ab41e8e903a2fc9762c0a64125d29d4e8b3e66796d71f8eab4d9c961a5", Instant.ofEpochSecond(1760000000L)));
    }
    @Test void aceptaMilisegundos() throws Exception {
        assertTrue(FirmaWebhookMercadoPago.valida(SECRETO, ID, REQUEST,
                firmar("1760000000123"), Instant.ofEpochSecond(1760000000L)));
    }
    @Test void rechazaManipulacionDeIdentificadoresYSecreto() throws Exception {
        String f = firmar("1760000000"); Instant ahora = Instant.ofEpochSecond(1760000000L);
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID+"X", REQUEST, f, ahora));
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID, REQUEST+"X", f, ahora));
        assertFalse(FirmaWebhookMercadoPago.valida("otra", ID, REQUEST, f, ahora));
    }
    @Test void rechazaFirmaVencidaOFutura() throws Exception {
        String f = firmar("1760000000");
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID, REQUEST, f, Instant.ofEpochSecond(1760000301L)));
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID, REQUEST, f, Instant.ofEpochSecond(1759999699L)));
    }
    @Test void rechazaFirmaAmbiguaIncompletaYOrdenReal() throws Exception {
        Instant ahora = Instant.ofEpochSecond(1760000000L); String f = firmar("1760000000");
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID, REQUEST, f+",ts=1760000000", ahora));
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID, REQUEST, "ts=1760000000,v1=xx", ahora));
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID, null, f, ahora));
        assertFalse(FirmaWebhookMercadoPago.valida(SECRETO, ID.replace("ORDTST", "ORD"), REQUEST, f, ahora));
    }
}
