package com.almaanimal.api.dto;

import jakarta.validation.constraints.*;

public record CategoriaRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotNull Boolean activo,
        @NotNull @Min(0) @Max(9999) Integer orden,
        @Pattern(regexp = "FLORAL|ACCESORIOS|OTROS") String grupo,
        @Pattern(regexp = "#[0-9a-fA-F]{6}") String color,
        @Size(max = 250) String descripcion,
        @Size(max = 12) java.util.List<com.almaanimal.api.model.Caracteristicas.Definicion> caracteristicas) {
    public CategoriaRequest(String nombre, Boolean activo, Integer orden, String grupo, String color, String descripcion) {
        this(nombre, activo, orden, grupo, color, descripcion, null);
    }
    public CategoriaRequest(String nombre, Boolean activo, Integer orden) {
        this(nombre, activo, orden, null, null, null);
    }
}
