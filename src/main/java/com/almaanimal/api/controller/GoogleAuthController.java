package com.almaanimal.api.controller;

import com.almaanimal.api.dto.AuthResponse;
import com.almaanimal.api.dto.GoogleLoginRequest;
import com.almaanimal.api.dto.GoogleRegistroRequest;
import com.almaanimal.api.dto.UsuarioResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.service.GoogleRegistroService;
import com.almaanimal.api.service.GoogleTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/google")
@Tag(name = "Autenticación Google")
public class GoogleAuthController {
    private final GoogleTokenService googleTokenService;
    private final GoogleRegistroService googleRegistroService;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    public GoogleAuthController(GoogleTokenService googleTokenService,
            GoogleRegistroService googleRegistroService, UsuarioRepository usuarioRepository,
            JwtService jwtService, PasswordEncoder passwordEncoder) {
        this.googleTokenService = googleTokenService;
        this.googleRegistroService = googleRegistroService;
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }
    @PostMapping @Transactional
    @Operation(summary = "Iniciar sesión, registrar o vincular Google con contraseña (solo Cliente)")
    public AuthResponse iniciarSesion(@Valid @RequestBody GoogleLoginRequest request) {
        var identidad = googleTokenService.verificar(request.credential());
        Usuario usuario = usuarioRepository.findByGoogleSub(identidad.sub()).orElse(null);
        if (usuario == null) {
            usuario = usuarioRepository.buscarCorreoParaVincular(identidad.correo()).orElse(null);
            if (usuario == null) {
                if (!identidad.perfilCompleto()) {
                    throw new BusinessException("No existe una cuenta con este correo. Completa tu registro.", HttpStatus.NOT_FOUND);
                }
                // Solo nombres de la identidad verificada en el servidor. La creación conserva
                // las verificaciones de unicidad y genera una sesión Cliente, nunca de equipo.
                return googleRegistroService.registrar(new GoogleRegistroRequest(request.credential(),
                        identidad.nombre().trim(), identidad.apellidos().trim()));
            }
            verificarAcceso(usuario);
            if (usuario.getGoogleSub() != null && !identidad.sub().equals(usuario.getGoogleSub())) {
                throw new BusinessException("La cuenta ya está vinculada a otra identidad de Google. Contacta con soporte.", HttpStatus.FORBIDDEN);
            }
            if (usuario.getGoogleSub() == null) {
                if (request.contrasena() == null || request.contrasena().isBlank()) {
                    throw new BusinessException("Confirma tu contraseña de Alma Animal para vincular Google.", HttpStatus.CONFLICT);
                }
                if (!passwordEncoder.matches(request.contrasena(), usuario.getContrasenaHash())) {
                    throw new BusinessException("La contraseña de Alma Animal es incorrecta.", HttpStatus.UNAUTHORIZED);
                }
                usuario.setGoogleSub(identidad.sub());
                usuarioRepository.saveAndFlush(usuario);
            }
        }
        verificarAcceso(usuario);
        if (!identidad.correo().equalsIgnoreCase(usuario.getCorreo())) {
            throw new BusinessException("El correo de Google cambió. Contacta con soporte.", HttpStatus.FORBIDDEN);
        }
        return new AuthResponse(jwtService.generar(usuario), UsuarioResponse.from(usuario));
    }
    private void verificarAcceso(Usuario u) {
        if (u.isBloqueado()) throw new BusinessException("No se puede iniciar sesión con esta cuenta. Contacta con soporte.", HttpStatus.FORBIDDEN);
        if (u.getRol() != Rol.CLIENTE) throw new BusinessException("Para esta cuenta utiliza el inicio de sesión tradicional", HttpStatus.FORBIDDEN);
        if (!u.isCorreoVerificado()) throw new BusinessException("Activa primero tu cuenta mediante el correo de Alma Animal", HttpStatus.FORBIDDEN);
    }
    @PostMapping("/registro") @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar una cuenta Cliente con Google")
    public AuthResponse registrar(@Valid @RequestBody GoogleRegistroRequest request) { return googleRegistroService.registrar(request); }
}
