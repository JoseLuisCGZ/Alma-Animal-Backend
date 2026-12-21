package com.almaanimal.api.security;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.*;
class CookiesSesionTest {
    @Test void atributosProduccionYLocal() {
        var e=new MockEnvironment(); e.setActiveProfiles("prod");
        var c=CookiesSesion.crear(e,"jwt-demo");
        assertEquals("__Host-alma_session",c.getName()); assertTrue(c.isHttpOnly()); assertTrue(c.isSecure());
        assertEquals("Lax",c.getSameSite()); assertEquals("/",c.getPath()); assertNull(c.getDomain());
        assertEquals(0,CookiesSesion.crear(e,null).getMaxAge().getSeconds());
        e.setActiveProfiles("local"); assertFalse(CookiesSesion.crear(e,"jwt-demo").isSecure());
        e.setActiveProfiles("local","prod"); assertTrue(CookiesSesion.crear(e,"jwt-demo").isSecure());
    }
    @Test void soloCookieCorrectaYNoDuplicada() {
        var e=new MockEnvironment(); e.setActiveProfiles("prod"); var r=new MockHttpServletRequest();
        r.addHeader("Authorization","Bearer demo"); assertNull(CookiesSesion.leer(r,e));
        r.setCookies(new Cookie("alma_session","local")); assertNull(CookiesSesion.leer(r,e));
        r.setCookies(new Cookie("__Host-alma_session","uno")); assertEquals("uno",CookiesSesion.leer(r,e));
        r.setCookies(new Cookie("__Host-alma_session","uno"),new Cookie("__Host-alma_session","dos")); assertNull(CookiesSesion.leer(r,e));
    }
}
