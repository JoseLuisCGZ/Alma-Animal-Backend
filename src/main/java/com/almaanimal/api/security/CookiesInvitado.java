package com.almaanimal.api.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseCookie;

/** Independiente de la cookie de las cuentas registradas. */
public final class CookiesInvitado {
    private CookiesInvitado() {}
    public static String nombre(Environment e) { return CookiesSesion.local(e) ? "alma_guest" : "__Host-alma_guest"; }
    public static String leer(HttpServletRequest r, Environment e) {
        String token = null;
        if (r.getCookies() != null) for (Cookie c : r.getCookies()) {
            if (nombre(e).equals(c.getName())) {
                if (token != null) return null;
                token = c.getValue();
                if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return null;
            }
        }
        return token;
    }
    public static ResponseCookie crear(Environment e, String token) {
        var b = ResponseCookie.from(nombre(e), token == null ? "" : token)
                .httpOnly(true).secure(!CookiesSesion.local(e)).sameSite("Lax").path("/");
        if (token == null) b.maxAge(0);
        return b.build();
    }
}
