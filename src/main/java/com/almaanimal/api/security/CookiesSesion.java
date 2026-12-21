package com.almaanimal.api.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.ResponseCookie;

public final class CookiesSesion {
    private CookiesSesion() {}
    public static boolean local(Environment e) { return e.acceptsProfiles(Profiles.of("local & !prod")); }
    public static String nombre(Environment e) { return local(e) ? "alma_session" : "__Host-alma_session"; }
    public static String leer(HttpServletRequest r, Environment e) {
        String token = null;
        if (r.getCookies() != null) for (Cookie c : r.getCookies()) {
            if (nombre(e).equals(c.getName())) {
                if (token != null) return null; // Rechazar cookies duplicadas.
                token = c.getValue();
            }
        }
        return token == null || token.isBlank() ? null : token;
    }
    public static ResponseCookie crear(Environment e, String token) {
        // Cookie de sesion del navegador: el JWT impone la caducidad real.
        var b = ResponseCookie.from(nombre(e), token == null ? "" : token)
                .httpOnly(true).secure(!local(e)).sameSite("Lax").path("/");
        if (token == null) b.maxAge(0);
        return b.build();
    }
}
