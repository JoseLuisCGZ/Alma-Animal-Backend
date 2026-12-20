package com.almaanimal.api.service;

import com.almaanimal.api.dto.*;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos";
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UsuarioService usuarioService;
    public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, UsuarioService usuarioService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.usuarioService = usuarioService;
    }
    public AuthResponse login(LoginRequest request) {
        Usuario u = usuarioRepository.findByCorreoIgnoreCase(request.correo().trim())
                .orElseThrow(() -> new BadCredentialsException(MENSAJE_CREDENCIALES));
        if (u.isBloqueado() || !passwordEncoder.matches(request.contrasena(), u.getContrasenaHash())) {
            throw new BadCredentialsException(MENSAJE_CREDENCIALES);
        }
        if (!u.accesoHabilitado()) {
            throw new BadCredentialsException("Verifica tu correo mediante el enlace de activación o recuperación de cuenta");
        }
        return new AuthResponse(jwtService.generar(u), UsuarioResponse.from(u));
    }
    public AuthResponse renovar(String token) {
        Claims claims;
        try { claims = jwtService.leer(token); }
        catch (JwtException | IllegalArgumentException ex) {
            throw new BadCredentialsException("El token no es válido o ha expirado");
        }
        Usuario u = usuarioRepository.findByCorreoIgnoreCase(claims.getSubject())
                .orElseThrow(() -> new BadCredentialsException("El usuario de la sesión ya no existe"));
        Object id = claims.get("uid");
        if (!(id instanceof Number n) || u.getId() == null || u.getId().longValue() != n.longValue()
                || !u.getRol().name().equals(claims.get("rol", String.class))
                || !JwtService.sesionVigente(u, claims)) {
            throw new BadCredentialsException("La sesión ya no es válida. Inicia sesión nuevamente");
        }
        return new AuthResponse(jwtService.renovar(u, claims), UsuarioResponse.from(u));
    }
    public UsuarioResponse registrar(RegistroRequest r) {
        return usuarioService.crear(new UsuarioRequest(r.nombre(), r.apellidos(), r.correo(),
                r.contrasena(), Rol.CLIENTE.name()));
    }
}
