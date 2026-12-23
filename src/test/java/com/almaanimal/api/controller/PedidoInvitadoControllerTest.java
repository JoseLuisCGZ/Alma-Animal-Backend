package com.almaanimal.api.controller;

import com.almaanimal.api.config.SecurityConfig;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.pagos.PagoPedidoService;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtAuthFilter;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.security.TokenCorreo;
import com.almaanimal.api.service.InvitadoService;
import com.almaanimal.api.service.PedidoInvitadoService;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers=PedidoInvitadoController.class,properties={"app.cors.allowed-origins=http://localhost:5173","app.orders.local-test-enabled=true","app.payments.mercadopago.orders-local-enabled=true"})
@Import({SecurityConfig.class,JwtAuthFilter.class})
@ActiveProfiles("local")
class PedidoInvitadoControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtService jwt;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean InvitadoService invitados;
    @MockitoBean PedidoInvitadoService pedidos;
    @MockitoBean PagoPedidoService pagos;
    @Test void listaSinCookieRechazadaPorServicio() throws Exception {
        when(pedidos.listar(null)).thenThrow(new BusinessException("Verifica tu correo",HttpStatus.UNAUTHORIZED));
        mvc.perform(get("/api/v1/invitados/pedidos")).andExpect(status().isUnauthorized());
        verify(pedidos).listar(null);
    }
    @Test void listaUsaSoloCookieYNoAlmacenaRespuesta() throws Exception {
        String token=TokenCorreo.generar(); when(pedidos.listar(token)).thenReturn(List.of());
        mvc.perform(get("/api/v1/invitados/pedidos").cookie(new Cookie("alma_guest",token)))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
        verify(pedidos).listar(token);
    }
    @Test void iniciarSinCsrfRechazado() throws Exception {
        mvc.perform(post("/api/v1/invitados/pedidos/3/pago/iniciar").cookie(new Cookie("alma_guest",TokenCorreo.generar())))
                .andExpect(status().isForbidden());
        verifyNoInteractions(pagos);
    }
    @Test void estadoSinPagoDevuelve204() throws Exception {
        String token=TokenCorreo.generar();
        mvc.perform(get("/api/v1/invitados/pedidos/3/pago").cookie(new Cookie("alma_guest",token)))
                .andExpect(status().isNoContent());
        verify(pagos).estadoInvitado(3L,token,invitados);
    }
    @Test void rutasNoDeclaradasNoSonPublicas() throws Exception {
        mvc.perform(get("/api/v1/invitados/pedidos/3/interno").cookie(new Cookie("alma_guest",TokenCorreo.generar())))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(pedidos,pagos);
    }
}
