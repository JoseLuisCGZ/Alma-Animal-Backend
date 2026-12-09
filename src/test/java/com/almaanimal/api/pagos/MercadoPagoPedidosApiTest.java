package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MercadoPagoPedidosApiTest {
    private static final String ID = "ORDTST01KS5AJ6HTK2HRQ3XJ3C2JCKP9";
    private static final String REF = "alma-pedido-demo";
    private static final BigDecimal TOTAL = new BigDecimal("14990");
    private ObjectNode datos(String estado, String detalle) {
        var n = new ObjectMapper().createObjectNode();
        n.put("id", ID).put("external_reference", REF).put("type", "online")
            .put("processing_mode", "manual").put("currency", "CLP").put("total_amount", "14990.00")
            .put("status", estado).put("status_detail", detalle);
        return n;
    }
    private MercadoPagoPedidosApi.Orden leer(ObjectNode n) { return MercadoPagoPedidosApi.interpretar(n, REF, TOTAL, ID); }
    @Test void creadaSinMontoNoAcredita() { assertFalse(leer(datos("created", "")).acreditado()); }
    @Test void montoExactoAcredita() { assertTrue(leer(datos("processed", "accredited").put("total_paid_amount", "14990")).acreditado()); }
    @Test void montoParcialNoAcredita() { assertThrows(BusinessException.class, () -> leer(datos("processed", "accredited").put("total_paid_amount", "1000"))); }
    @Test void referenciaAjenaRechazada() { assertThrows(BusinessException.class, () -> leer(datos("created", "").put("external_reference", "otra"))); }
    @Test void monedaAjenaRechazada() { assertThrows(BusinessException.class, () -> leer(datos("created", "").put("currency", "USD"))); }
    @Test void totalAjenoRechazado() { assertThrows(BusinessException.class, () -> leer(datos("created", "").put("total_amount", "1000"))); }
    @Test void noDevuelveEnlaceAjeno() { assertThrows(BusinessException.class, () -> leer(datos("created", "").put("checkout_url", "https://example.com/checkout/a"))); }
    @Test void noLiberaSiProcesando() { assertFalse(leer(datos("processing", "in_process")).cancelado()); }
    @Test void cancelacionVerificada() { assertTrue(leer(datos("canceled", "canceled").put("total_paid_amount", "0")).cancelado()); }
    @Test void cancelacionConPagoNoLibera() { assertFalse(leer(datos("canceled", "canceled").put("total_paid_amount", "1000")).cancelado()); }
    @Test void cancelacionConMontoInvalidoNoLibera() { assertFalse(leer(datos("canceled", "canceled").put("total_paid_amount", "no-numerico")).cancelado()); }
    @Test void montoClpDesdeMysqlSinDecimales() {
        assertEquals("16980", MercadoPagoPedidosApi.montoClp(new BigDecimal("16980.00")));
    }
    @Test void montoClpNoRedondeaFracciones() {
        assertThrows(BusinessException.class, () -> MercadoPagoPedidosApi.montoClp(new BigDecimal("16980.25")));
    }
    @Test void montoClpNoAceptaCero() {
        assertThrows(BusinessException.class, () -> MercadoPagoPedidosApi.montoClp(BigDecimal.ZERO));
    }
}
