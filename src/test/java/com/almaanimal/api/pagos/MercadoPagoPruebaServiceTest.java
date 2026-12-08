package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class MercadoPagoPruebaServiceTest {
    private static final UUID INTENTO = UUID.fromString("12345678-1234-4234-8234-123456789012");
    private static final String ID = "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";
    private static final String URL = "https://api.mercadopago.com/v1/orders";
    private MockRestServiceServer servidor;
    private MercadoPagoPruebaService servicio;
    private RestClient cliente;
    @BeforeEach void preparar() {
        var builder = RestClient.builder().baseUrl("https://api.mercadopago.com");
        servidor = MockRestServiceServer.bindTo(builder).build();
        cliente = builder.build();
        servicio = new MercadoPagoPruebaService(cliente, "token-ficticio", "127.0.0.1");
    }
    private String respuesta(String id, String estado, String detalle, String pagado, String enlace) {
        return """
                {"id":"%s","external_reference":"alma-animal-demo-%s","type":"online",
                "processing_mode":"manual","currency":"CLP","total_amount":"1000",
                "total_paid_amount":"%s","status":"%s","status_detail":"%s","checkout_url":"%s"}
                """.formatted(id, INTENTO, pagado, estado, detalle, enlace);
    }
    @Test void creaOrdenManualConIdempotencia() {
        servidor.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token-ficticio"))
                .andExpect(header("X-Idempotency-Key", INTENTO.toString()))
                .andExpect(jsonPath("$.processing_mode").value("manual"))
                .andExpect(jsonPath("$.total_amount").value("1000"))
                .andExpect(jsonPath("$.items[0].quantity").value(1))
                .andRespond(withSuccess(respuesta(ID,"created","created","0","https://www.mercadopago.cl/checkout/v1/redirect?order_id="+ID), MediaType.APPLICATION_JSON));
        var orden = servicio.crear(INTENTO);
        assertEquals(ID, orden.id()); assertNotNull(orden.checkoutUrl()); assertFalse(orden.acreditado());
        servidor.verify();
    }
    @Test void noDevuelveCheckoutDeProduccion() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess(respuesta("ORD01KS5AJ6HTK2HRQ3XJ3C2JCKP9","created","created","0","https://www.mercadopago.cl/checkout/v1/redirect"),MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> servicio.crear(INTENTO)); servidor.verify();
    }
    @Test void rechazaEnlaceExterno() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess(respuesta(ID,"created","created","0","https://example.com/checkout/"),MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> servicio.crear(INTENTO)); servidor.verify();
    }
    @Test void acreditaSoloMontoCompletoVerificado() {
        servidor.expect(requestTo(URL+"/"+ID)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(respuesta(ID,"processed","accredited","1000",""),MediaType.APPLICATION_JSON));
        assertTrue(servicio.consultar(ID).acreditado()); servidor.verify();
    }
    @Test void noAcreditaMontoParcial() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuesta(ID,"processed","accredited","500",""),MediaType.APPLICATION_JSON));
        assertFalse(servicio.consultar(ID).acreditado()); servidor.verify();
    }
    @Test void noConsultaIdentificadorDeProduccion() {
        assertThrows(BusinessException.class, () -> servicio.consultar("ORD12345")); servidor.verify();
    }
    @Test void ocultaErrorRemoto() {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("token-ficticio"));
        var error = assertThrows(BusinessException.class, () -> servicio.crear(INTENTO));
        assertFalse(error.getMessage().contains("token-ficticio")); servidor.verify();
    }
    @Test void exigeServidorLocalYToken() {
        assertThrows(BusinessException.class, () -> new MercadoPagoPruebaService(cliente,"token-ficticio","0.0.0.0").crear(INTENTO));
        assertThrows(BusinessException.class, () -> new MercadoPagoPruebaService(cliente,"","127.0.0.1").crear(INTENTO));
        servidor.verify();
    }

    private String respuestaSinDatosPago(String estado, String enlaceJson) {
        return """
                {"id":"%s","external_reference":"alma-animal-demo-%s","type":"online",
                "processing_mode":"manual","currency":"CLP","total_amount":"1000",
                "status":"%s"%s}
                """.formatted(ID, INTENTO, estado, enlaceJson);
    }
    @Test void consultaOrdenCreadaSinDatosDePagoConEnlace() {
        String enlace = "https://www.mercadopago.cl/checkout/v1/redirect?order_id=" + ID;
        servidor.expect(requestTo(URL+"/"+ID)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(respuestaSinDatosPago("created", ",\"checkout_url\":\""+enlace+"\""), MediaType.APPLICATION_JSON));
        var orden = servicio.consultar(ID);
        assertNull(orden.pagado()); assertNull(orden.detalleEstado());
        assertEquals(enlace, orden.checkoutUrl()); assertFalse(orden.acreditado()); servidor.verify();
    }
    @Test void consultaOrdenCreadaSinEnlaceNiDatosDePago() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuestaSinDatosPago("created", ""), MediaType.APPLICATION_JSON));
        var orden = servicio.consultar(ID);
        assertNull(orden.checkoutUrl()); assertNull(orden.pagado()); assertFalse(orden.acreditado()); servidor.verify();
    }
    @Test void creaOrdenSinDatosDePago() {
        String enlace = "https://www.mercadopago.cl/checkout/v1/redirect?order_id=" + ID;
        servidor.expect(requestTo(URL)).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(respuestaSinDatosPago("created", ",\"checkout_url\":\""+enlace+"\""), MediaType.APPLICATION_JSON));
        var orden = servicio.crear(INTENTO);
        assertEquals(enlace, orden.checkoutUrl()); assertNull(orden.pagado()); assertFalse(orden.acreditado()); servidor.verify();
    }
    @Test void noAcreditaOrdenProcesadaSinDatosDePago() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuestaSinDatosPago("processed", ""), MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> servicio.consultar(ID)); servidor.verify();
    }
    @Test void noAceptaEnlaceAjenoEnConsulta() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuestaSinDatosPago("created", ",\"checkout_url\":\"https://example.com/checkout/\""), MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> servicio.consultar(ID)); servidor.verify();
    }
    @Test void montoNoNumericoEnCreadaSeMantieneDesconocido() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuesta(ID,"created","created","no-numerico",""),MediaType.APPLICATION_JSON));
        var orden = servicio.consultar(ID);
        assertNull(orden.pagado()); assertFalse(orden.acreditado()); servidor.verify();
    }
    @Test void textoNullEnCreadaNoAcredita() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuesta(ID,"created","created","null",""),MediaType.APPLICATION_JSON));
        var orden = servicio.consultar(ID);
        assertNull(orden.pagado()); assertFalse(orden.acreditado()); servidor.verify();
    }
    @Test void montoConEspaciosSeInterpreta() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuesta(ID,"created","created"," 0.00 ",""),MediaType.APPLICATION_JSON));
        var orden = servicio.consultar(ID);
        assertEquals(0, orden.pagado().signum()); assertFalse(orden.acreditado()); servidor.verify();
    }
    @Test void montoNoNumericoEnProcesadaSeRechaza() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuesta(ID,"processed","accredited","null",""),MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> servicio.consultar(ID)); servidor.verify();
    }
    @Test void montoPositivoEnCreadaSeRechaza() {
        servidor.expect(requestTo(URL+"/"+ID)).andRespond(withSuccess(respuesta(ID,"created","created","1000",""),MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> servicio.consultar(ID)); servidor.verify();
    }
}
