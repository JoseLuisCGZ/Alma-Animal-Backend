package com.almaanimal.api.dto;

import com.almaanimal.api.model.Boleta;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record BoletaResponse(
        Long id, Long usuarioId, String clienteNombre, String clienteCorreo,
        String clienteTelefono, String envioRegion, String envioComuna,
        String envioDireccion, BigDecimal subtotal, BigDecimal total,
        String estado, LocalDateTime fecha, List<DetalleResponse> detalles,
        String cupon, BigDecimal descuento, BigDecimal costoEnvio,
        String codigoSeguimiento, LocalDateTime fechaExpiracion) {

    public static BoletaResponse from(Boleta b) {
        return new BoletaResponse(
                b.getId(), b.getUsuario() == null ? null : b.getUsuario().getId(),
                b.getClienteNombre(), b.getClienteCorreo(), b.getClienteTelefono(),
                b.getEnvioRegion(), b.getEnvioComuna(), b.getEnvioDireccion(),
                b.getSubtotal(), b.getTotal(), b.getEstado(), b.getFecha(),
                b.getDetalles().stream().map(DetalleResponse::from).toList(),
                b.getCupon(), b.getDescuento(), b.getCostoEnvio(),
                b.getCodigoSeguimiento(), b.getFechaExpiracion());
    }
}
