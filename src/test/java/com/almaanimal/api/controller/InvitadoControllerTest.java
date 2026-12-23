package com.almaanimal.api.controller;

import com.almaanimal.api.config.SecurityConfig;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtAuthFilter;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.security.TokenCorreo;
import com.almaanimal.api.service.InvitadoService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers=InvitadoController.class, properties={"app.cors.allowed-origins=http://localhost:5173","app.orders.local-test-enabled=true"})
@Import({SecurityConfig.class,JwtAuthFilter.class})
@ActiveProfiles("local")
class InvitadoControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtService jwt;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean InvitadoService invitados;
    @Test void inicioSinCsrfRechazado() throws Exception {
        mvc.perform(post("/api/v1/invitados/iniciar").contentType(MediaType.APPLICATION_JSON).content("{\"correo\":\"prueba@example.com\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(invitados);
    }
    @Test void confirmacionEmiteCookieSinTokenEnJson() throws Exception {
        String desafio=TokenCorreo.generar(),token=TokenCorreo.generar();
        when(invitados.confirmar(desafio,"123456")).thenReturn(new InvitadoService.Sesion(new InvitadoService.Identidad(1L,"prueba@example.com"),token));
        mvc.perform(post("/api/v1/invitados/confirmar").cookie(new Cookie("alma_csrf","demo"))
                .header("X-XSRF-TOKEN","demo").contentType(MediaType.APPLICATION_JSON)
                .content("{\"desafio\":\""+desafio+"\",\"codigo\":\"123456\"}"))
                .andExpect(status().isOk()).andExpect(cookie().value("alma_guest",token))
                .andExpect(cookie().httpOnly("alma_guest",true)).andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.id").value(1)).andExpect(jsonPath("$.correo").value("prueba@example.com"));
    }
    @Test void correoInvalidoNoLlegaAlServicio() throws Exception {
        mvc.perform(post("/api/v1/invitados/iniciar").cookie(new Cookie("alma_csrf","demo")).header("X-XSRF-TOKEN","demo")
                .contentType(MediaType.APPLICATION_JSON).content("{\"correo\":\"invalido\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(invitados);
    }
}
