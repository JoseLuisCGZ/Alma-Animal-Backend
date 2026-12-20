package com.almaanimal.api.dto;
import com.almaanimal.api.model.Usuario;
/** Listado administrativo: no incluye RUN, edad, dirección, teléfono, hashes ni identidad Google. */
public record UsuarioResumen(Long id, String nombre, String apellidos, String correo,
                             String tipoUsuario, boolean bloqueado) {
    public static UsuarioResumen from(Usuario u) {
        return new UsuarioResumen(u.getId(), u.getNombre(), u.getApellidos(),
                u.getCorreo(), u.getRol().getEtiqueta(), u.isBloqueado());
    }
}
