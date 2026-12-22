package com.almaanimal.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EliminarCuentaRequest(
        @NotBlank @Size(max = 72) String actual,
        @NotBlank @Size(max = 20) String confirmacion) {}
