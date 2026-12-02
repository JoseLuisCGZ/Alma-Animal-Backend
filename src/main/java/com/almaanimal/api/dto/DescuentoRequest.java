package com.almaanimal.api.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public record DescuentoRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{3,20}") String codigo,
        @NotNull @Min(1) @Max(99) Integer porcentaje,
        @NotNull Boolean activo,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin) { }
