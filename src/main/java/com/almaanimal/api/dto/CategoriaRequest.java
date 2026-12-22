package com.almaanimal.api.dto;

import jakarta.validation.constraints.*;

public record CategoriaRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotNull Boolean activo,
        @NotNull @Min(0) @Max(9999) Integer orden) { }
