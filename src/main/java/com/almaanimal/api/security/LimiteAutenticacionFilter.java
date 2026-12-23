package com.almaanimal.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** No es un bean servlet: se instala una sola vez en SecurityFilterChain. */
public final class LimiteAutenticacionFilter extends OncePerRequestFilter {
    private final LimiteAutenticacion limite;

    public LimiteAutenticacionFilter() { this(new LimiteAutenticacion()); }
    LimiteAutenticacionFilter(LimiteAutenticacion limite) { this.limite = limite; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!"POST".equals(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }
        String ruta = request.getServletPath();
        if (ruta == null || ruta.isEmpty()) {
            ruta = request.getRequestURI().substring(request.getContextPath().length());
        }
        LimiteAutenticacion.Operacion operacion = switch (ruta) {
            case "/api/v1/auth/login", "/api/v1/auth/google" -> LimiteAutenticacion.Operacion.LOGIN;
            case "/api/v1/auth/registro", "/api/v1/auth/google/registro", "/api/v1/auth/codigo/iniciar" -> LimiteAutenticacion.Operacion.REGISTRO;
            case "/api/v1/auth/correo/solicitar", "/api/v1/auth/codigo/reenviar" -> LimiteAutenticacion.Operacion.CORREO;
            case "/api/v1/auth/correo/confirmar", "/api/v1/auth/codigo/confirmar" -> LimiteAutenticacion.Operacion.CONFIRMAR;
            case "/api/v1/auth/perfil/contrasena", "/api/v1/auth/perfil/eliminar" -> LimiteAutenticacion.Operacion.CLAVE;
            case "/api/v1/invitados/iniciar" -> LimiteAutenticacion.Operacion.REGISTRO;
            case "/api/v1/invitados/reenviar" -> LimiteAutenticacion.Operacion.CORREO;
            case "/api/v1/invitados/confirmar" -> LimiteAutenticacion.Operacion.CONFIRMAR;
            default -> null;
        };
        if (operacion == null) {
            chain.doFilter(request, response);
            return;
        }
        // No confiar en X-Forwarded-For aportado por el cliente.
        int espera = limite.segundosEspera(request.getRemoteAddr(), operacion);
        if (espera == 0) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(429);
        response.setHeader("Retry-After", Integer.toString(espera));
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"Demasiadas solicitudes. Intenta nuevamente mas tarde.\"}");
    }
}
