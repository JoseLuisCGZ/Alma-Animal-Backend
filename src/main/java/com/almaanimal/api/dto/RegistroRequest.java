package com.almaanimal.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Registro público: el rol se determina exclusivamente en el servidor. */
public record RegistroRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotBlank @Size(max = 100) String apellidos,
        @NotBlank @Email @Size(max = 100) String correo,
        @NotBlank @Size(min = 12, max = 64) String contrasena
) {}
