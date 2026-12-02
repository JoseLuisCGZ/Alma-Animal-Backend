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

    public GoogleAuthController(
            GoogleTokenService googleTokenService,
            GoogleRegistroService googleRegistroService,
            UsuarioRepository usuarioRepository,
            JwtService jwtService
    ) {
        this.googleTokenService = googleTokenService;
        this.googleRegistroService = googleRegistroService;
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
    }

    @PostMapping
    @Operation(summary = "Iniciar sesión con Google")
    public AuthResponse iniciarSesion(
            @Valid @RequestBody GoogleLoginRequest request
    ) {
        GoogleTokenService.Identidad identidad =
                googleTokenService.verificar(request.credential());

        // Primero buscamos por el identificador único de Google.
        Usuario usuario = usuarioRepository
                .findByGoogleSub(identidad.sub())
                .orElse(null);

        if (usuario == null) {
            usuario = usuarioRepository
                    .findByCorreoIgnoreCase(identidad.correo())
                    .orElseThrow(() -> new BusinessException(
                            "Esta cuenta de Google no está registrada en Alma Animal. Regístrate primero.",
                            HttpStatus.BAD_REQUEST
                    ));

            if (usuario.getGoogleSub() != null) {
                throw new BusinessException(
                        "Esta cuenta está vinculada a otra identidad de Google",
                        HttpStatus.FORBIDDEN
                );
            }

            // Solo permitimos vincular automáticamente
            // cuentas Cliente. Las cuentas administrativas
            // requieren un procedimiento independiente.
            if (usuario.getRol() != Rol.CLIENTE) {
                throw new BusinessException(
                        "Para esta cuenta utiliza el inicio de sesión tradicional",
                        HttpStatus.FORBIDDEN
                );
            }

            usuario.setGoogleSub(identidad.sub());
            usuarioRepository.save(usuario);
        }

        return new AuthResponse(
                jwtService.generar(usuario),
                UsuarioResponse.from(usuario)
        );
    }

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar una cuenta Cliente con Google")
    public AuthResponse registrar(
            @Valid @RequestBody GoogleRegistroRequest request
    ) {
        return googleRegistroService.registrar(request);
    }
}