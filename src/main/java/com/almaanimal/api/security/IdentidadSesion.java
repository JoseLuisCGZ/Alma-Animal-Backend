package com.almaanimal.api.security;

import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import java.util.Objects;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;

/** Vincula el titular leído en una transacción con la identidad autenticada al entrar.
 * No se confía únicamente en un correo que puede volver a registrarse. */
public record IdentidadSesion(Long id, long version) {
    public static void comprobar(Usuario u) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        // Los métodos también son invocados internamente y en pruebas unitarias sin HTTP.
        // Las rutas HTTP de cliente están protegidas por SecurityConfig y JwtAuthFilter.
        if (auth == null) return;
        if (!auth.isAuthenticated() || !(auth.getDetails() instanceof IdentidadSesion identidad)
                || u == null || !Objects.equals(identidad.id(), u.getId())
                || identidad.version() != u.getVersionSesion() || u.getRol() != Rol.CLIENTE
                || !u.accesoHabilitado() || !u.getCorreo().equalsIgnoreCase(auth.getName()))
            throw new BadCredentialsException("Debes iniciar sesión nuevamente.");
    }
}
