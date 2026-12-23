package com.almaanimal.api.dto;

import com.almaanimal.api.model.DetalleBoleta;
import java.math.BigDecimal;

public record DetalleResponse(
        Long id,
        String productoId,
        String productoNombre,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal,
        String varianteId, String varianteColor, String varianteTalla) {
    public DetalleResponse(Long id, String productoId, String productoNombre, Integer cantidad,
            BigDecimal precioUnitario, BigDecimal subtotal) {
        this(id, productoId, productoNombre, cantidad, precioUnitario, subtotal, null, null, null);
    }

    public static DetalleResponse from(DetalleBoleta d) {
        return new DetalleResponse(
                d.getId(),
                d.getProducto().getId(),
                d.getProducto().getNombre(),
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad())),
                d.getVarianteId(), d.getVarianteColor(), d.getVarianteTalla());
    }
}
