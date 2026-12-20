package com.almaanimal.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos mínimos de una cuenta; en edición interna no se permite cambiar correo, rol ni clave. */
public record UsuarioRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotBlank @Size(max = 100) String apellidos,
        @NotBlank @Email @Size(max = 100) String correo,
        @Size(min = 12, max = 64) String contrasena,
        @NotBlank String tipoUsuario
) {}
