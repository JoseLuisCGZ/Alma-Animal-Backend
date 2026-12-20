package com.almaanimal.api.controller;

import com.almaanimal.api.dto.AuthResponse;
import com.almaanimal.api.dto.LoginRequest;
import com.almaanimal.api.dto.RegistroRequest;
import com.almaanimal.api.dto.UsuarioResponse;

import com.almaanimal.api.service.AuthService;
import com.almaanimal.api.service.CuentaCorreoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(
        name = "Autenticación",
        description = "Inicio de sesión, registro y renovación JWT"
)
public class AuthController {

    private final AuthService authService;

    private final CuentaCorreoService cuentaCorreo;

    public AuthController(AuthService authService, CuentaCorreoService cuentaCorreo) {
        this.authService = authService;
        this.cuentaCorreo = cuentaCorreo;
    }

    @Operation(
            summary = "Iniciar sesión",
            description = "Devuelve un JWT y los datos del usuario"
    )
    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request
    ) {
        return authService.login(request);
    }

    @Operation(
            summary = "Registrar cliente",
            description = "Crea una cuenta con rol Cliente"
    )
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse registro(
            @Valid @RequestBody RegistroRequest request
    ) {
        cuentaCorreo.validarRegistro(request.correo());
        UsuarioResponse usuario = authService.registrar(request);
        cuentaCorreo.solicitar(usuario.correo());
        return usuario;
    }

    @Operation(
            summary = "Renovar JWT",
            description = "Requiere un JWT vigente. " +
                    "La renovación conserva el límite máximo de sesión."
    )
    @PostMapping("/renovar")
    public AuthResponse renovar(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {
        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {
            throw new BadCredentialsException(
                    "Debes enviar un token Bearer válido"
            );
        }

        return authService.renovar(
                authorization.substring(7)
        );
    }
}