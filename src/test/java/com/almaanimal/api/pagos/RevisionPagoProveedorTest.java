package com.almaanimal.api.pagos;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RevisionPagoProveedorTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final String ref = "alma-pedido-demo";
    private MercadoPagoPedidosApi.Orden orden(String estado, boolean cancelado) {
        return new MercadoPagoPedidosApi.Orden("ORDTST123456789012", estado, null, null,
                "https://www.mercadopago.cl/checkout/demo", false, cancelado);
    }
    @Test void pagoEncontradoNoAcreditaNiReabre() throws Exception {
        var n = mapper.readTree("{\"paging\":{\"total\":1},\"results\":[{\"external_reference\":\"alma-pedido-demo\",\"status\":\"approved\",\"live_mode\":true}]}");
        var o = MercadoPagoPedidosApi.contrastarPagos(orden("created", false), n, ref);
        assertEquals("revision", o.estado()); assertEquals("pagos_encontrados", o.detalle());
        assertNull(o.url()); assertFalse(o.acreditado()); assertFalse(o.cancelado());
    }
    @Test void noLiberaReservaSiHayPago() throws Exception {
        var n = mapper.readTree("{\"paging\":{\"total\":1},\"results\":[{\"external_reference\":\"alma-pedido-demo\"}]}");
        assertFalse(MercadoPagoPedidosApi.contrastarPagos(orden("canceled", true), n, ref).cancelado());
    }
    @Test void respuestaVaciaValidaConservaOrden() throws Exception {
        var n = mapper.readTree("{\"paging\":{\"total\":0},\"results\":[]}");
        var o = orden("created", false);
        assertSame(o, MercadoPagoPedidosApi.contrastarPagos(o, n, ref));
    }
    @Test void respuestaIncompletaOReferenciaAjenaNoHabilitaCobro() throws Exception {
        for (String json : new String[]{"{}", "{\"paging\":{\"total\":1},\"results\":[]}", "{\"paging\":{\"total\":1},\"results\":[{\"external_reference\":\"otra\"}]}"}) {
            var o = MercadoPagoPedidosApi.contrastarPagos(orden("created", false), mapper.readTree(json), ref);
            assertEquals("revision", o.estado()); assertNull(o.url());
        }
    }
    @Test void acreditacionDeOrdersEsLaFuenteAutoritativa() {
        var o = new MercadoPagoPedidosApi.Orden("ORDTST123456789012", "processed", "accredited", new BigDecimal("14990"), null, true, false);
        assertSame(o, MercadoPagoPedidosApi.contrastarPagos(o, null, ref));
    }
}
