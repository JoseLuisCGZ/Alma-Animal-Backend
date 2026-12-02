package com.almaanimal.api.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SeguimientoRequest(@NotBlank @Size(max = 100) String codigoSeguimiento) {}
