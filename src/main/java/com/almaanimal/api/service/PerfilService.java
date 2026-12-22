package com.almaanimal.api.service;

import com.almaanimal.api.dto.CambioClavePerfilRequest;
import com.almaanimal.api.dto.PerfilRequest;
import com.almaanimal.api.dto.UsuarioResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.security.LimiteClavePerfil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PerfilService {
    private final UsuarioRepository usuarios;
    private final JwtService jwt;
    private final PasswordEncoder encoder;
    private final LimiteClavePerfil limite;
    private final JdbcTemplate db;

    public PerfilService(UsuarioRepository usuarios, JwtService jwt, PasswordEncoder encoder,
            LimiteClavePerfil limite, JdbcTemplate db) {
        this.usuarios = usuarios; this.jwt = jwt; this.encoder = encoder; this.limite = limite; this.db = db;
    }

    // Revalidar la identidad y version del JWT BAJO el bloqueo de usuario, no solo en el filtro.
    private Usuario titular(String token) {
        if (token == null || token.isBlank()) throw sinSesion();
        Claims c;
        try { c = jwt.leer(token); }
        catch (JwtException | IllegalArgumentException ex) { throw sinSesion(); }
        if (!(c.get("uid") instanceof Number n)) throw sinSesion();
        Usuario u = usuarios.buscarParaAdministrar(n.longValue()).orElseThrow(PerfilService::sinSesion);
        if (u.getId() == null || u.getId().longValue() != n.longValue()
                || !u.getCorreo().equalsIgnoreCase(c.getSubject())
                || !u.getRol().name().equals(c.get("rol", String.class))
                || !JwtService.sesionVigente(u, c)) throw sinSesion();
        if (u.getRol() != Rol.CLIENTE) throw new BusinessException("Esta operación está disponible solo para clientes.", HttpStatus.FORBIDDEN);
        return u;
    }

    @Transactional
    public UsuarioResponse actualizar(String token, PerfilRequest r) {
        Usuario u = titular(token);
        String nombre = texto(r.nombre(), 50), apellidos = texto(r.apellidos(), 100);
        String telefono = texto(r.telefono(), 20), region = texto(r.region(), 100);
        String comuna = texto(r.comuna(), 100), direccion = texto(r.direccion(), 300);
        if (nombre == null || apellidos == null) throw invalido("Completa nombre y apellidos.");
        if (telefono != null && (!telefono.matches("[+0-9 ()-]+")
                || telefono.replaceAll("[^0-9]", "").length() < 7
                || telefono.replaceAll("[^0-9]", "").length() > 15))
            throw invalido("Indica un teléfono válido o deja el campo vacío.");
        if (region != null || comuna != null || direccion != null) {
            if (direccion == null || !ComunasPerfil.contiene(region, comuna))
                throw invalido("Selecciona una región, su comuna y una dirección, o elimina la dirección completa.");
        }
        u.setNombre(nombre); u.setApellidos(apellidos); u.setTelefono(telefono);
        u.setRegion(region); u.setComuna(comuna); u.setDireccion(direccion);
        return UsuarioResponse.from(usuarios.saveAndFlush(u));
    }

    @Transactional
    public void cambiarClave(String token, CambioClavePerfilRequest r) {
        Usuario u = titular(token);
        limite.comprobar(u.getId());
        String actual = r.actual(), nueva = r.nueva();
        if (actual == null || actual.isBlank() || actual.getBytes(StandardCharsets.UTF_8).length > 72
                || nueva == null || nueva.isBlank() || nueva.length() < 12 || nueva.length() > 64
                || nueva.getBytes(StandardCharsets.UTF_8).length > 72)
            throw invalido("Usa una contraseña nueva de 12 a 64 caracteres y como máximo 72 bytes.");
        // 403, no 401: una clave incorrecta no debe cerrar una sesion todavia valida.
        if (!encoder.matches(actual, u.getContrasenaHash()))
            throw new BusinessException("La contraseña actual no es correcta.", HttpStatus.FORBIDDEN);
        if (actual.equals(nueva)) throw invalido("Elige una contraseña distinta a la actual.");
        u.setContrasenaHash(encoder.encode(nueva));
        u.revocarSesiones();
        usuarios.saveAndFlush(u);
        // Los enlaces emitidos con la version anterior quedan invalidados; retirar tambien sus filas.
        db.update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=?", u.getId());
    }

    private static String texto(String v, int maximo) {
        if (v == null) return null;
        if (v.length() > maximo || v.codePoints().anyMatch(Character::isISOControl))
            throw invalido("Uno de los datos no es válido o supera su longitud máxima.");
        String limpio = v.strip();
        return limpio.isBlank() ? null : limpio;
    }
    private static BusinessException invalido(String m) { return new BusinessException(m, HttpStatus.BAD_REQUEST); }
    private static BadCredentialsException sinSesion() { return new BadCredentialsException("Debes iniciar sesión nuevamente."); }
}
