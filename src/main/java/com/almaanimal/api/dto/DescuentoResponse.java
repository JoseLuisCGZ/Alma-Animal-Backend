package com.almaanimal.api.dto;

import com.almaanimal.api.model.Descuento;
import java.time.LocalDateTime;

public record DescuentoResponse(Long id, String codigo, Integer porcentaje,
                                boolean activo, LocalDateTime fechaInicio,
                                LocalDateTime fechaFin) {
    public static DescuentoResponse from(Descuento d) {
        return new DescuentoResponse(d.getId(), d.getCodigo(), d.getPorcentaje(),
                d.isActivo(), d.getFechaInicio(), d.getFechaFin());
    }
}
