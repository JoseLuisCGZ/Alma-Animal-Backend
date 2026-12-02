package com.almaanimal.api.dto;
import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public record TarifaEnvioRequest(
        @DecimalMin("0") @Digits(integer = 10, fraction = 0) BigDecimal costo,
        @NotNull Boolean activo) {}
