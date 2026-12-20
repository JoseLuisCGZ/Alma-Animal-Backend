package com.almaanimal.api.dto;

import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.almaanimal.api.model.Usuario;

/** Respuesta para el propio titular autenticado. Los campos históricos no se exponen. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UsuarioResponse(Long id, String run, String nombre, String apellidos,
        String correo, String telefono, LocalDate fechaNacimiento, String tipoUsuario,
        String region, String comuna, String direccion) {
    public static UsuarioResponse from(Usuario u) {
        return new UsuarioResponse(u.getId(), null, u.getNombre(), u.getApellidos(),
                u.getCorreo(), u.getTelefono(), null, u.getRol().getEtiqueta(),
                u.getRegion(), u.getComuna(), u.getDireccion());
    }
}
