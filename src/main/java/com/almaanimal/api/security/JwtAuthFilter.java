package com.almaanimal.api.security;

import com.almaanimal.api.repository.UsuarioRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    public JwtAuthFilter(JwtService jwtService, UsuarioRepository usuarioRepository) {
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String cabecera = request.getHeader("Authorization");
        if (cabecera != null && cabecera.startsWith("Bearer ")) {
            SecurityContextHolder.clearContext();
            try {
                Claims claims = jwtService.leer(cabecera.substring(7));
                String correo = claims.getSubject(), rol = claims.get("rol", String.class);
                Object id = claims.get("uid");
                if (correo != null && rol != null && id instanceof Number n) {
                    usuarioRepository.findByCorreoIgnoreCase(correo).ifPresent(u -> {
                        if (u.getId() != null && u.getId().longValue() == n.longValue() && u.getRol() != null
                                && u.getRol().name().equals(rol) && JwtService.sesionVigente(u, claims)) {
                            var a = new SimpleGrantedAuthority("ROLE_" + u.getRol().name());
                            SecurityContextHolder.getContext().setAuthentication(
                                    new UsernamePasswordAuthenticationToken(u.getCorreo(), null, List.of(a)));
                        }
                    });
                }
            } catch (JwtException | IllegalArgumentException ex) { SecurityContextHolder.clearContext(); }
        }
        chain.doFilter(request, response);
    }
}
