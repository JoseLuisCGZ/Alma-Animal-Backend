package com.almaanimal.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleLoginRequest(
        @NotBlank(message = "La credencial de Google es obligatoria")
        @Size(max = 8192) String credential,
        @Size(max = 72) String contrasena
) {
    public GoogleLoginRequest(String credential) { this(credential, null); }
}
