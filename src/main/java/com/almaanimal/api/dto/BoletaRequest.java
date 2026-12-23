package com.almaanimal.api.dto;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record BoletaRequest(
        @NotBlank(message = "El nombre del cliente es obligatorio")
        @Size(max = 150) String clienteNombre,
        @NotBlank(message = "El correo del cliente es obligatorio")
        @Email @Size(max = 100) String clienteCorreo,
        @Size(max = 20) String clienteTelefono,
        @NotBlank(message = "La región de envío es obligatoria")
        @Size(max = 100) String envioRegion,
        @NotBlank(message = "La comuna de envío es obligatoria")
        @Size(max = 100) String envioComuna,
        @NotBlank(message = "La dirección de envío es obligatoria")
        @Size(max = 300) String envioDireccion,
        @NotEmpty(message = "La compra debe incluir al menos un producto")
        @Size(max = 100) @Valid List<@NotNull ItemRequest> items,
        @Size(max = 20) String cupon,
        @NotBlank(message = "La clave de solicitud es obligatoria")
        @Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}",
                message = "Clave de solicitud inválida") String solicitudId,
        Boolean condicionesAceptadas,
        @Size(max = 40) String versionCondiciones) {

    // Las solicitudes antiguas no adquieren una aceptación implícita.
    public BoletaRequest(String clienteNombre, String clienteCorreo,
                         String clienteTelefono, String envioRegion,
                         String envioComuna, String envioDireccion,
                         List<ItemRequest> items, String cupon, String solicitudId) {
        this(clienteNombre, clienteCorreo, clienteTelefono, envioRegion,
             envioComuna, envioDireccion, items, cupon, solicitudId, null, null);
    }

    public BoletaRequest(String clienteNombre, String clienteCorreo,
                         String clienteTelefono, String envioRegion,
                         String envioComuna, String envioDireccion,
                         List<ItemRequest> items, String cupon) {
        this(clienteNombre, clienteCorreo, clienteTelefono, envioRegion,
             envioComuna, envioDireccion, items, cupon, null);
    }

    public BoletaRequest(String clienteNombre, String clienteCorreo,
                         String clienteTelefono, String envioRegion,
                         String envioComuna, String envioDireccion,
                         List<ItemRequest> items) {
        this(clienteNombre, clienteCorreo, clienteTelefono, envioRegion,
             envioComuna, envioDireccion, items, null);
    }
}
