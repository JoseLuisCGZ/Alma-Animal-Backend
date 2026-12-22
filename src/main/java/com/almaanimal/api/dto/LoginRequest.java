package com.almaanimal.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no es válido")
        String correo,

        @NotBlank(message = "La contraseña es obligatoria")
        String contrasena,
        @jakarta.validation.constraints.Size(max=64)
        String codigoMfa) {
    public LoginRequest(String correo,String contrasena) { this(correo,contrasena,null); }
}
