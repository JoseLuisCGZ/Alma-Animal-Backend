package com.almaanimal.api.security;

import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.repository.UsuarioRepository;
import java.util.Optional;
import jakarta.servlet.http.Cookie;
import org.springframework.mock.env.MockEnvironment;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtBloqueoTest {
    private final JwtService jwt = new JwtService("clave-de-prueba-con-mas-de-treinta-y-dos-caracteres-123",60);
    private Usuario cliente() {
        Usuario u=new Usuario(); u.setId(1L); u.setCorreo("demo@example.com"); u.setRol(Rol.CLIENTE); u.marcarCorreoVerificado(); return u;
    }
    @Test void bloqueoYRehabilitacionInvalidanTokenAnterior() {
        Usuario u=cliente(); var claims=jwt.leer(jwt.generar(u));
        assertTrue(JwtService.sesionVigente(u,claims));
        u.cambiarBloqueo(true); assertFalse(JwtService.sesionVigente(u,claims));
        assertThrows(BadCredentialsException.class,()->jwt.generar(u));
        u.cambiarBloqueo(false); assertFalse(JwtService.sesionVigente(u,claims));
        assertThrows(BadCredentialsException.class,()->jwt.renovar(u,claims));
        assertTrue(JwtService.sesionVigente(u,jwt.leer(jwt.generar(u))));
    }
    @Test void filtroRealNoAutenticaTokenRevocado() throws Exception {
        Usuario u=cliente(); String token=jwt.generar(u);
        UsuarioRepository repo=mock(UsuarioRepository.class);
        when(repo.findByCorreoIgnoreCase(u.getCorreo())).thenReturn(Optional.of(u));
        JwtAuthFilter filtro=new JwtAuthFilter(jwt,repo,new MockEnvironment().withProperty("spring.profiles.active","prod"));
        try {
            assertTrue(autentica(filtro,token));
            u.cambiarBloqueo(true); assertFalse(autentica(filtro,token));
            u.cambiarBloqueo(false); assertFalse(autentica(filtro,token));
            assertTrue(autentica(filtro,jwt.generar(u)));
        } finally { SecurityContextHolder.clearContext(); }
    }
    private boolean autentica(JwtAuthFilter filtro,String token) throws Exception {
        SecurityContextHolder.clearContext();
        MockHttpServletRequest request=new MockHttpServletRequest(); request.setCookies(new Cookie("__Host-alma_session",token));
        filtro.doFilter(request,new MockHttpServletResponse(),(req,res)->{});
        return SecurityContextHolder.getContext().getAuthentication()!=null;
    }
}
