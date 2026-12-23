package com.almaanimal.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ItemRequest(
        @NotBlank(message = "El producto es obligatorio")
        String productoId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad mínima es 1")
        Integer cantidad,
        @jakarta.validation.constraints.Pattern(regexp = "[0-9a-f]{64}", message = "Identificador de variante inválido")
        String varianteId) {
    public ItemRequest(String productoId, Integer cantidad) { this(productoId, cantidad, null); }
}
