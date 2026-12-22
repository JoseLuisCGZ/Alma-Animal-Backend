package com.almaanimal.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Solo campos que el titular puede cambiar. No incluye id, correo ni rol. */
public record PerfilRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotBlank @Size(max = 100) String apellidos,
        @Size(max = 20) String telefono,
        @Size(max = 100) String region,
        @Size(max = 100) String comuna,
        @Size(max = 300) String direccion) {}
