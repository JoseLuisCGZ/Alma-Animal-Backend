package com.almaanimal.api.service;

import com.almaanimal.api.dto.AuthResponse;
import com.almaanimal.api.dto.GoogleRegistroRequest;
import com.almaanimal.api.dto.UsuarioResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GoogleRegistroService {
    private static final SecureRandom ALEATORIO = new SecureRandom();
    private final GoogleTokenService googleTokenService;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    public GoogleRegistroService(GoogleTokenService googleTokenService, UsuarioRepository usuarioRepository,
                                 JwtService jwtService, PasswordEncoder passwordEncoder) {
        this.googleTokenService = googleTokenService;
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }
    @Transactional
    public AuthResponse registrar(GoogleRegistroRequest r) {
        var identidad = googleTokenService.verificar(r.credential());
        if (usuarioRepository.findByGoogleSub(identidad.sub()).isPresent()) {
            throw new BusinessException("Esta cuenta de Google ya está registrada", HttpStatus.CONFLICT);
        }
        if (usuarioRepository.existsByCorreoIgnoreCase(identidad.correo())) {
            throw new BusinessException("Este correo ya existe en Alma Animal. Inicia sesión.", HttpStatus.CONFLICT);
        }
        Usuario u = new Usuario();
        u.setGoogleSub(identidad.sub());
        u.setCorreo(identidad.correo());
        u.setNombre(r.nombre().trim());
        u.setApellidos(r.apellidos().trim());
        u.setRol(Rol.CLIENTE);
        u.marcarCorreoVerificado();
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        u.setContrasenaHash(passwordEncoder.encode(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)));
        Usuario guardado = usuarioRepository.save(u);
        return new AuthResponse(jwtService.generar(guardado), UsuarioResponse.from(guardado));
    }
}
