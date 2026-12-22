package com.almaanimal.api.security;

import com.almaanimal.api.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private static final long MAX_SESION_MS = 8L * 60 * 60 * 1000;
    private final SecretKey clave;
    private final long expiracionMs;
    public JwtService(@Value("${app.jwt.secret}") String secreto, @Value("${app.jwt.expiration-minutes}") long minutos) {
        if (minutos <= 0) throw new IllegalArgumentException("La duración del JWT debe ser positiva");
        clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        expiracionMs = minutos * 60_000L;
    }
    public static boolean sesionVigente(Usuario u, Claims claims) {
        if (!u.accesoHabilitado()) return false;
        if (u.getRol() != com.almaanimal.api.model.Rol.CLIENTE && !Boolean.TRUE.equals(claims.get("mfa"))) return false;
        Object version = claims.get("versionSesion");
        // Tokens anteriores a la migración se aceptan solo si nunca hubo un cambio de bloqueo.
        if (version == null) return u.getVersionSesion() == 0;
        return version instanceof Number n && n.longValue() == u.getVersionSesion();
    }
    public String generar(Usuario usuario) {
        if (usuario.getRol() != com.almaanimal.api.model.Rol.CLIENTE) throw new BadCredentialsException("Segundo factor obligatorio");
        return emitir(usuario, System.currentTimeMillis(), false);
    }
    public String generarEquipoVerificado(Usuario usuario) {
        if (usuario.getRol() == com.almaanimal.api.model.Rol.CLIENTE) throw new BadCredentialsException("Rol inválido para segundo factor de equipo");
        return emitir(usuario, System.currentTimeMillis(), true);
    }
    public String renovar(Usuario usuario, Claims anterior) {
        if (!sesionVigente(usuario, anterior)) throw new BadCredentialsException("La sesión ya no es válida");
        Object valor = anterior.get("inicioSesion");
        long inicio;
        if (valor instanceof Number n) inicio = n.longValue();
        else if (anterior.getIssuedAt() != null) inicio = anterior.getIssuedAt().getTime();
        else throw new BadCredentialsException("El token no contiene una fecha de inicio válida");
        long ahora = System.currentTimeMillis();
        if (inicio <= 0 || inicio > ahora || ahora - inicio >= MAX_SESION_MS) {
            throw new BadCredentialsException("Se alcanzó el tiempo máximo de sesión. Inicia sesión nuevamente.");
        }
        return emitir(usuario, inicio, Boolean.TRUE.equals(anterior.get("mfa")));
    }
    private String emitir(Usuario usuario, long inicio, boolean mfa) {
        if (!usuario.accesoHabilitado()) throw new BadCredentialsException("La cuenta no está disponible");
        long ahora = System.currentTimeMillis();
        long expiracion = Math.min(ahora + expiracionMs, inicio + MAX_SESION_MS);
        if (expiracion <= ahora) throw new BadCredentialsException("La sesión ha expirado");
        return Jwts.builder().subject(usuario.getCorreo())
                .claim("rol", usuario.getRol().name()).claim("uid", usuario.getId())
                .claim("inicioSesion", inicio).claim("versionSesion", usuario.getVersionSesion()).claim("mfa",mfa)
                .issuedAt(new Date(ahora)).expiration(new Date(expiracion)).signWith(clave).compact();
    }
    public Claims leer(String token) {
        return Jwts.parser().verifyWith(clave).build().parseSignedClaims(token).getPayload();
    }
}
