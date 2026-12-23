package com.almaanimal.api.pagos;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EntornoMercadoPagoTest {
    private static final String PRUEBA = "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";
    private static final String REAL = "ORD01M28P44G5FG8RJPM579EH56FV";
    @Test void separaIdentificadores() {
        assertTrue(EntornoMercadoPago.PRUEBA.idValido(PRUEBA));
        assertFalse(EntornoMercadoPago.PRODUCCION.idValido(PRUEBA));
        assertTrue(EntornoMercadoPago.PRODUCCION.idValido(REAL));
        assertFalse(EntornoMercadoPago.PRUEBA.idValido(REAL));
    }
    @Test void modoExplicitoNoConfundeAmbientes() {
        assertFalse(EntornoMercadoPago.PRODUCCION.coincideModo(false));
        assertFalse(EntornoMercadoPago.PRODUCCION.coincideModo(null));
        assertTrue(EntornoMercadoPago.PRODUCCION.coincideModo(true));
        assertTrue(EntornoMercadoPago.PRUEBA.coincideModo(false));
    }
    @Test void rechazaCredencialDePrueba() {
        assertThrows(IllegalArgumentException.class,()->ConfiguracionMercadoPagoProduccion.validar("TEST-demo","firma","123","https://almaanimal.cl"));
    }
    @Test void rechazaRetornoAjenoOInseguro() {
        for (String url : new String[]{"http://almaanimal.cl","https://almaanimal.cl.ejemplo.com","https://almaanimal.cl@ejemplo.com","https://almaanimal.cl/?x=1"})
            assertThrows(IllegalArgumentException.class,()->ConfiguracionMercadoPagoProduccion.validar("demo-no-real","firma","123",url));
    }
    @Test void configuracionCompletaPasaSoloValidacionLocal() {
        assertDoesNotThrow(()->ConfiguracionMercadoPagoProduccion.validar("demo-no-real","firma","123","https://almaanimal.cl"));
    }
    @Test void cuerpoComercialNoDicePruebaYUsaTotalServidor() {
        var cuerpo=PagoProduccionPreparado.cuerpo(1L,"alma-demo",new BigDecimal("14990.00"),"demo@example.com");
        assertEquals("14990",cuerpo.get("total_amount"));
        assertTrue(cuerpo.toString().contains("https://almaanimal.cl/pago/1"));
        assertFalse(cuerpo.toString().contains("pedido de prueba"));
        assertTrue(cuerpo.toString().contains("demo@example.com"));
    }
}
