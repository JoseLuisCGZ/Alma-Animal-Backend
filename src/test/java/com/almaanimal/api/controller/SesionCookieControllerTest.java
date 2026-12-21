package com.almaanimal.api.controller;

import com.almaanimal.api.config.SecurityConfig;
import com.almaanimal.api.dto.AuthResponse;
import com.almaanimal.api.dto.UsuarioResponse;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtAuthFilter;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.service.AuthService;
import com.almaanimal.api.service.CuentaCorreoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers={AuthController.class,SesionController.class},properties="app.cors.allowed-origins=http://localhost:5173")
@Import({SecurityConfig.class,JwtAuthFilter.class})
@ActiveProfiles("prod")
class SesionCookieControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean AuthService auth;
    @MockitoBean CuentaCorreoService correo;
    @MockitoBean JwtService jwt;
    @MockitoBean UsuarioRepository usuarios;
    @Test void loginNoDevuelveJwtEnJsonYExigeCsrf() throws Exception {
        String datos="{\"correo\":\"demo@example.com\",\"contrasena\":\"clave-de-prueba-123\"}";
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isForbidden());
        verifyNoInteractions(auth);
        var r=mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie",containsString("__Host-alma_csrf="))).andReturn();
        String token=json.readTree(r.getResponse().getContentAsString()).get("token").asText();
        assertFalse(token.isBlank());
        Usuario u=new Usuario();u.setId(7L);u.setCorreo("demo@example.com");
        Claims c=mock(Claims.class);when(c.getExpiration()).thenReturn(new Date(System.currentTimeMillis()+60000));
        when(jwt.leer("jwt-demo")).thenReturn(c);
        when(auth.login(any())).thenReturn(new AuthResponse("jwt-demo",UsuarioResponse.from(u)));
        mvc.perform(post("/api/v1/auth/login").cookie(new Cookie("__Host-alma_csrf",token))
                .header("X-XSRF-TOKEN",token).contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.usuario.id").value(7)).andExpect(jsonPath("$.expiraEn").isNumber())
                .andExpect(header().string("Set-Cookie",containsString("__Host-alma_session=jwt-demo")))
                .andExpect(header().string("Set-Cookie",containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie",containsString("Secure")));
    }
}
