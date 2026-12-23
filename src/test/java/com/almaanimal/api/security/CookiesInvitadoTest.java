package com.almaanimal.api.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.*;

class CookiesInvitadoTest {
    @Test void cookieLocalSeparada() {
        var e=new MockEnvironment(); e.setActiveProfiles("local");
        var c=CookiesInvitado.crear(e,TokenCorreo.generar());
        assertEquals("alma_guest",c.getName()); assertTrue(c.isHttpOnly()); assertFalse(c.isSecure());
        assertEquals("Lax",c.getSameSite()); assertEquals("/",c.getPath());
        assertNotEquals(CookiesSesion.nombre(e),c.getName());
    }
    @Test void cookieProduccionSegura() {
        var e=new MockEnvironment(); e.setActiveProfiles("prod");
        var c=CookiesInvitado.crear(e,TokenCorreo.generar());
        assertEquals("__Host-alma_guest",c.getName()); assertTrue(c.isSecure()); assertTrue(c.isHttpOnly());
        assertNull(c.getDomain()); assertEquals(0,CookiesInvitado.crear(e,null).getMaxAge().getSeconds());
    }
    @Test void rechazaDuplicadasYFormatoInvalido() {
        var e=new MockEnvironment(); e.setActiveProfiles("local"); var r=new MockHttpServletRequest();
        String token=TokenCorreo.generar();
        r.setCookies(new Cookie("alma_guest",token)); assertEquals(token,CookiesInvitado.leer(r,e));
        r.setCookies(new Cookie("alma_guest",token),new Cookie("alma_guest",token)); assertNull(CookiesInvitado.leer(r,e));
        r.setCookies(new Cookie("alma_guest","invalido")); assertNull(CookiesInvitado.leer(r,e));
        r.setCookies(new Cookie("alma_session",token)); assertNull(CookiesInvitado.leer(r,e));
    }
}
