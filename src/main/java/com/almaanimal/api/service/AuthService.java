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
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final String MENSAJE_CREDENCIALES = "Correo o contraseña incorrectos";
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UsuarioService usuarioService;
    private final MfaEquipoService mfa;
    public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, UsuarioService usuarioService, MfaEquipoService mfa) {
        this.mfa = mfa;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.usuarioService = usuarioService;
    }
    public AuthResponse login(LoginRequest request) {
        Usuario u = usuarioRepository.findByCorreoIgnoreCase(request.correo().trim())
                .orElseThrow(() -> new BadCredentialsException(MENSAJE_CREDENCIALES));
        com.almaanimal.api.auditoria.AuditoriaContexto.login(u.getId(), u.getRol().name());
        if (u.isBloqueado() || !passwordEncoder.matches(request.contrasena(), u.getContrasenaHash())) {
            throw new BadCredentialsException(MENSAJE_CREDENCIALES);
        }
        if (!u.accesoHabilitado()) {
            throw new BadCredentialsException("Verifica tu correo mediante el enlace de activación o recuperación de cuenta");
        }
        if (u.getRol() != Rol.CLIENTE) {
            var resultado = mfa.verificar(u, request.codigoMfa());
            switch (resultado) {
                case REQUERIDO -> throw new com.almaanimal.api.exception.BusinessException("MFA_REQUERIDO", org.springframework.http.HttpStatus.CONFLICT);
                case NO_CONFIGURADO -> throw new com.almaanimal.api.exception.BusinessException("Configura primero el segundo factor con el responsable técnico.", org.springframework.http.HttpStatus.FORBIDDEN);
                case LIMITE -> throw new com.almaanimal.api.exception.BusinessException("Demasiados intentos. Espera cinco minutos.", org.springframework.http.HttpStatus.TOO_MANY_REQUESTS);
                case NO_DISPONIBLE -> throw new com.almaanimal.api.exception.BusinessException("Segundo factor no disponible. Contacta con soporte.", org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE);
                case INVALIDO -> throw new BadCredentialsException("Código de seguridad incorrecto, vencido o ya utilizado.");
                case OK -> {
                    com.almaanimal.api.auditoria.AuditoriaContexto.recuperacionVerificada(request.codigoMfa());
                    return new AuthResponse(jwtService.generarEquipoVerificado(u), UsuarioResponse.from(u));
                }
            }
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
    public SesionPublica consultarSesion(String token) {
        Claims claims = leerSesion(token);
        Usuario u = usuarioRepository.findByCorreoIgnoreCase(claims.getSubject())
                .orElseThrow(() -> new BadCredentialsException("Debes iniciar sesión"));
        if (!corresponde(u, claims)) throw new BadCredentialsException("Debes iniciar sesión");
        return new SesionPublica(UsuarioResponse.from(u), claims.getExpiration().getTime());
    }
    private Claims leerSesion(String token) {
        if (token == null || token.isBlank()) throw new BadCredentialsException("Debes iniciar sesión");
        try { return jwtService.leer(token); }
        catch (JwtException | IllegalArgumentException ex) { throw new BadCredentialsException("Debes iniciar sesión"); }
    }
    private static boolean corresponde(Usuario u, Claims claims) {
        Object id = claims.get("uid");
        return id instanceof Number n && u.getId() != null && u.getId().longValue() == n.longValue()
                && u.getCorreo().equalsIgnoreCase(claims.getSubject())
                && u.getRol().name().equals(claims.get("rol", String.class)) && JwtService.sesionVigente(u,claims);
    }
    // Revoca todas las sesiones actuales de esa cuenta. Una cookie anterior no puede revocar una nueva sesion.
    @Transactional
    public void cerrarSesiones(String token) {
        Claims claims;
        try { claims = leerSesion(token); } catch (BadCredentialsException ex) { return; }
        if (!(claims.get("uid") instanceof Number n)) return;
        usuarioRepository.buscarParaAdministrar(n.longValue()).ifPresent(u -> {
            if (corresponde(u,claims)) u.revocarSesiones();
        });
    }
    public UsuarioResponse registrar(RegistroRequest r) {
        return usuarioService.crear(new UsuarioRequest(r.nombre(), r.apellidos(), r.correo(),
                r.contrasena(), Rol.CLIENTE.name()));
    }
}
