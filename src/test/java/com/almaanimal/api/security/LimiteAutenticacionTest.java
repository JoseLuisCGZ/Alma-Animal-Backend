package com.almaanimal.api.security;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static com.almaanimal.api.security.LimiteAutenticacion.Operacion.*;
import static org.junit.jupiter.api.Assertions.*;

class LimiteAutenticacionTest {
    @Test void bloqueaLoginYSeRecuperaAlVencerVentana() {
        AtomicLong reloj = new AtomicLong();
        var limite = new LimiteAutenticacion(reloj::get, 10);
        for (int i = 0; i < 15; i++) assertEquals(0, limite.segundosEspera("ip1", LOGIN));
        assertEquals(300, limite.segundosEspera("ip1", LOGIN));
        reloj.addAndGet(Duration.ofMinutes(5).toNanos());
        assertEquals(0, limite.segundosEspera("ip1", LOGIN));
    }

    @Test void separaIpYFamiliaDeOperacion() {
        var limite = new LimiteAutenticacion(() -> 0, 10);
        for (int i = 0; i < 5; i++) assertEquals(0, limite.segundosEspera("ip1", REGISTRO));
        assertEquals(600, limite.segundosEspera("ip1", REGISTRO));
        assertEquals(0, limite.segundosEspera("ip1", LOGIN));
        assertEquals(0, limite.segundosEspera("ip2", REGISTRO));
    }

    @Test void limitaMemoriaYLiberaEntradasVencidas() {
        AtomicLong reloj = new AtomicLong();
        var limite = new LimiteAutenticacion(reloj::get, 1);
        assertEquals(0, limite.segundosEspera("ip1", LOGIN));
        assertEquals(60, limite.segundosEspera("ip2", LOGIN));
        reloj.addAndGet(Duration.ofMinutes(5).toNanos());
        assertEquals(0, limite.segundosEspera("ip2", LOGIN));
    }

    @Test void filtroDevuelve429YNoConfiaEnCabeceraEnviadaPorCliente() throws Exception {
        var filtro = new LimiteAutenticacionFilter(new LimiteAutenticacion(() -> 0, 10));
        for (int i = 0; i < 16; i++) {
            var req = new MockHttpServletRequest("POST", "/api/v1/auth/login");
            req.setRemoteAddr("127.0.0.1");
            req.addHeader("X-Forwarded-For", "192.0.2." + i);
            var res = new MockHttpServletResponse();
            var chain = new MockFilterChain();
            filtro.doFilter(req, res, chain);
            if (i < 15) {
                assertNotNull(chain.getRequest());
                assertEquals(200, res.getStatus());
            } else {
                assertNull(chain.getRequest());
                assertEquals(429, res.getStatus());
                assertEquals("300", res.getHeader("Retry-After"));
            }
        }
    }

    @Test void noLimitaCatalogo() throws Exception {
        var filtro = new LimiteAutenticacionFilter(new LimiteAutenticacion(() -> 0, 1));
        var req = new MockHttpServletRequest("GET", "/api/v1/productos");
        var chain = new MockFilterChain();
        filtro.doFilter(req, new MockHttpServletResponse(), chain);
        assertNotNull(chain.getRequest());
    }
}
