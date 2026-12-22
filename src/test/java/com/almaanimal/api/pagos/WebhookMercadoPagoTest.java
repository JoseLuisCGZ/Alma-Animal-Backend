package com.almaanimal.api.pagos;

import com.almaanimal.api.config.SecurityConfig;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtAuthFilter;
import com.almaanimal.api.security.JwtService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static com.almaanimal.api.pagos.FirmaWebhookMercadoPagoTest.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = WebhookMercadoPagoController.class, properties = {
        "app.cors.allowed-origins=http://localhost:5173",
        "app.payments.mercadopago.orders-local-enabled=true",
        "app.payments.mercadopago.webhook-local-enabled=true",
        "MERCADO_PAGO_WEBHOOK_SECRET=clave-ficticia-solo-prueba"})
@Import({SecurityConfig.class, JwtAuthFilter.class})
@ActiveProfiles("local")
class WebhookMercadoPagoTest {
    private static final String RUTA = "/api/v1/pagos/mercadopago/webhook";
    @Autowired MockMvc mvc;
    @MockitoBean JwtService jwt;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean PagoPedidoRepository pagos;
    @MockitoBean ConciliacionPagos conciliacion;

    private MockHttpServletRequestBuilder aviso(String firma) {
        return post(RUTA).param("data.id", ID).param("type", "order")
                .header("x-request-id", REQUEST).header("x-signature", firma)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"processed\",\"total\":1}");
    }
    private String firmaActual() throws Exception { return firmar(Long.toString(Instant.now().getEpochSecond())); }
    @Test void avisoValidoSinSesionNiCsrfSoloEncola() throws Exception {
        when(pagos.pedidoPendientePorOrden(ID)).thenReturn(Optional.of(3L));
        when(conciliacion.avisar(3L)).thenReturn(true);
        mvc.perform(aviso(firmaActual())).andExpect(status().isOk());
        verify(conciliacion).avisar(3L); verifyNoMoreInteractions(conciliacion);
    }
    @Test void firmaInvalidaNoConsultaBaseNiCola() throws Exception {
        mvc.perform(aviso("ts=1760000000,v1=00")).andExpect(status().isUnauthorized());
        verifyNoInteractions(pagos, conciliacion);
    }
    @Test void ordenDesconocidaNoEncola() throws Exception {
        when(pagos.pedidoPendientePorOrden(ID)).thenReturn(Optional.empty());
        mvc.perform(aviso(firmaActual())).andExpect(status().isOk());
        verifyNoInteractions(conciliacion);
    }
    @Test void colaLlenaPideReintento() throws Exception {
        when(pagos.pedidoPendientePorOrden(ID)).thenReturn(Optional.of(3L));
        when(conciliacion.avisar(3L)).thenReturn(false);
        mvc.perform(aviso(firmaActual())).andExpect(status().isServiceUnavailable());
    }
    @Test void otrasMutacionesSiguenRequiriendoCsrf() throws Exception {
        mvc.perform(post("/api/v1/auth/salir")).andExpect(status().isForbidden());
    }
    @Test void identificadorDuplicadoSeRechaza() throws Exception {
        mvc.perform(aviso(firmaActual()).param("data.id", ID)).andExpect(status().isUnauthorized());
        verifyNoInteractions(pagos, conciliacion);
    }
}
