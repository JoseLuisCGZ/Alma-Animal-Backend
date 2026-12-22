package com.almaanimal.api.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

public record DescuentoRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9-]{3,20}") String codigo,
        @NotNull @Min(1) @Max(99) Integer porcentaje,
        @NotNull Boolean activo,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFin,
        @Min(1) @Max(1000000) Integer limiteTotal,
        @Min(1) @Max(1000000) Integer limiteCliente,
        @DecimalMin("0") @Digits(integer = 10, fraction = 0) BigDecimal compraMinima) {
    public DescuentoRequest(String codigo, Integer porcentaje, Boolean activo,
                            LocalDateTime fechaInicio, LocalDateTime fechaFin) {
        this(codigo, porcentaje, activo, fechaInicio, fechaFin, null, null, null);
    }
}
