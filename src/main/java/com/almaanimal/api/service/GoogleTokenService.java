package com.almaanimal.api.service;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import com.almaanimal.api.exception.BusinessException;

@Service
public class GoogleTokenService {
    public record Identidad(String sub, String correo, String nombre, String apellidos) {
        public Identidad(String sub, String correo) { this(sub, correo, null, null); }
        public boolean perfilCompleto() {
            return nombre != null && !nombre.isBlank() && nombre.trim().length() <= 50
                    && apellidos != null && !apellidos.isBlank() && apellidos.trim().length() <= 100;
        }
    }
    private final NimbusJwtDecoder decoder;
    private final String clientId;
    public GoogleTokenService(@Value("${GOOGLE_CLIENT_ID:}") String clientId) {
        this.clientId = clientId.trim();
        this.decoder = NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build();
    }
    public Identidad verificar(String credential) {
        if (clientId.isBlank()) throw new BusinessException("El inicio de sesión con Google no está configurado", HttpStatus.SERVICE_UNAVAILABLE);
        if (credential == null || credential.isBlank()) throw new BadCredentialsException("Falta la credencial de Google");
        try {
            Jwt jwt = decoder.decode(credential);
            String issuer = jwt.getIssuer() == null ? "" : jwt.getIssuer().toString();
            if (!Set.of("https://accounts.google.com", "accounts.google.com").contains(issuer)) throw new BadCredentialsException("Emisor de Google no válido");
            if (!jwt.getAudience().contains(clientId)) throw new BadCredentialsException("La credencial no pertenece a Alma Animal");
            if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())) throw new BadCredentialsException("La credencial de Google expiró");
            Object verificado = jwt.getClaim("email_verified");
            boolean correoVerificado = Boolean.TRUE.equals(verificado) || "true".equalsIgnoreCase(String.valueOf(verificado));
            String correo = jwt.getClaimAsString("email"), sub = jwt.getSubject();
            if (!correoVerificado || correo == null || correo.isBlank() || correo.length() > 100 || sub == null || sub.isBlank() || sub.length() > 255) {
                throw new BadCredentialsException("Google no entregó una identidad verificada válida");
            }
            correo = correo.trim().toLowerCase(Locale.ROOT);
            int arroba = correo.lastIndexOf('@');
            if (arroba < 1 || arroba == correo.length() - 1) throw new BadCredentialsException("Correo de Google no válido");
            String dominio = correo.substring(arroba + 1);
            String hd = jwt.getClaimAsString("hd");
            // Google debe ser autoridad del correo: Gmail o dominio Workspace confirmado.
            if (!dominio.equals("gmail.com") && (hd == null || !hd.equalsIgnoreCase(dominio))) {
                throw new BadCredentialsException("Para este correo utiliza el registro o inicio de sesión tradicional");
            }
            return new Identidad(sub, correo, jwt.getClaimAsString("given_name"), jwt.getClaimAsString("family_name"));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BadCredentialsException("No se pudo verificar la credencial de Google");
        }
    }
    public String verificarCorreo(String credential) { return verificar(credential).correo(); }
}
