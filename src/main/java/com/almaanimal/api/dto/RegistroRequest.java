package com.almaanimal.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Registro público: el rol siempre será CLIENTE. */
public record RegistroRequest(
        @NotBlank(message = "El RUN es obligatorio")
        @Size(max = 9, message = "El RUN admite hasta 9 caracteres")
        String run,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 50, message = "El nombre admite hasta 50 caracteres")
        String nombre,

        @NotBlank(message = "Los apellidos son obligatorios")
        @Size(max = 100, message = "Los apellidos admiten hasta 100 caracteres")
        String apellidos,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no es válido")
        @Size(max = 100, message = "El correo admite hasta 100 caracteres")
        @jakarta.validation.constraints.Pattern(regexp = "(?i)^[^@\\s]+@(gmail[.]com|duoc[.]cl|profesor[.]duoc[.]cl)$", message = "Usa un correo Gmail o Duoc permitido") String correo,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, max = 20, message = "La contraseña debe tener entre 6 y 20 caracteres")
        String contrasena,

        @Size(max = 20, message = "El teléfono admite hasta 20 caracteres")
        String telefono,

        LocalDate fechaNacimiento,

        @NotBlank @Size(max = 100) String region,
        @NotBlank @Size(max = 100) String comuna,
        @NotBlank @Size(max = 300) String direccion) {
}
