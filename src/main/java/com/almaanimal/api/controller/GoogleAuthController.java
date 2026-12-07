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
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/google")
@Tag(name = "Autenticación Google")
public class GoogleAuthController {
    private final GoogleTokenService googleTokenService;
    private final GoogleRegistroService googleRegistroService;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;

    public GoogleAuthController(GoogleTokenService googleTokenService,
            GoogleRegistroService googleRegistroService,
            UsuarioRepository usuarioRepository, JwtService jwtService) {
        this.googleTokenService = googleTokenService;
        this.googleRegistroService = googleRegistroService;
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
    }

    @PostMapping
    @Operation(summary = "Iniciar sesión con Google (solo Cliente)")
    public AuthResponse iniciarSesion(@Valid @RequestBody GoogleLoginRequest request) {
        GoogleTokenService.Identidad identidad = googleTokenService.verificar(request.credential());
        // No vincular cuentas existentes automáticamente mediante un correo coincidente.
        Usuario usuario = usuarioRepository.findByGoogleSub(identidad.sub())
                .orElseThrow(() -> new BusinessException(
                        "No existe una cuenta vinculada a Google. Regístrate con Google o utiliza tu contraseña habitual.",
                        HttpStatus.BAD_REQUEST));
        if (usuario.getRol() != Rol.CLIENTE) {
            throw new BusinessException("Para esta cuenta utiliza el inicio de sesión tradicional", HttpStatus.FORBIDDEN);
        }
        if (!identidad.correo().equalsIgnoreCase(usuario.getCorreo())) {
            throw new BusinessException("El correo de Google cambió. Contacta con soporte.", HttpStatus.FORBIDDEN);
        }
        return new AuthResponse(jwtService.generar(usuario), UsuarioResponse.from(usuario));
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar una cuenta Cliente con Google")
    public AuthResponse registrar(@Valid @RequestBody GoogleRegistroRequest request) {
        return googleRegistroService.registrar(request);
    }
}
