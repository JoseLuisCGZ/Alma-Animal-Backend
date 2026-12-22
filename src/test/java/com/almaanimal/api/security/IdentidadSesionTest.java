package com.almaanimal.api.security;

import com.almaanimal.api.model.Usuario;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;

class IdentidadSesionTest {
    private Usuario titular(long id) {
        Usuario u = new Usuario(); u.setId(id); u.setCorreo("demo@example.com"); u.marcarCorreoVerificado();
        return u;
    }
    private void contexto(long id, long version) {
        var a = new UsernamePasswordAuthenticationToken("demo@example.com", null, List.of(new SimpleGrantedAuthority("ROLE_CLIENTE")));
        a.setDetails(new IdentidadSesion(id, version));
        SecurityContextHolder.getContext().setAuthentication(a);
    }
    @AfterEach void limpiar() { SecurityContextHolder.clearContext(); }
    @Test void aceptaIdentidadVigente() {
        contexto(7, 0); assertDoesNotThrow(() -> IdentidadSesion.comprobar(titular(7)));
    }
    @Test void correoReutilizadoNoHeredaSesion() {
        contexto(7, 0); assertThrows(BadCredentialsException.class, () -> IdentidadSesion.comprobar(titular(8)));
    }
    @Test void noAceptaVersionAnterior() {
        contexto(7, 0); Usuario u = titular(7); u.revocarSesiones();
        assertThrows(BadCredentialsException.class, () -> IdentidadSesion.comprobar(u));
    }
}
