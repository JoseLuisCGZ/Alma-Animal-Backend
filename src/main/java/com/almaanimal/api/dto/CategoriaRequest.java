package com.almaanimal.api.dto;

import jakarta.validation.constraints.*;

public record CategoriaRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotNull Boolean activo,
        @NotNull @Min(0) @Max(9999) Integer orden,
        @Pattern(regexp = "FLORAL|ACCESORIOS|OTROS") String grupo,
        @Pattern(regexp = "#[0-9a-fA-F]{6}") String color,
        @Size(max = 250) String descripcion) {
    public CategoriaRequest(String nombre, Boolean activo, Integer orden) {
        this(nombre, activo, orden, null, null, null);
    }
}
