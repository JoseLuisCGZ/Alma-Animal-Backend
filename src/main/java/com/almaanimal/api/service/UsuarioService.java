package com.almaanimal.api.service;

import com.almaanimal.api.dto.UsuarioRequest;
import com.almaanimal.api.dto.UsuarioResponse;
import com.almaanimal.api.dto.UsuarioResumen;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }
    @Transactional(readOnly = true)
    public List<UsuarioResumen> listar() {
        return usuarioRepository.findAll().stream().map(UsuarioResumen::from).toList();
    }
    @Transactional(readOnly = true)
    public UsuarioResumen obtener(Long id) {
        return UsuarioResumen.from(usuarioRepository.findById(id).orElseThrow(() -> noEncontrado(id)));
    }
    // Solo invocado por AuthService con el rol Cliente impuesto por el servidor.
    @Transactional
    public UsuarioResponse crear(UsuarioRequest r) {
        if (Rol.desde(r.tipoUsuario()) != Rol.CLIENTE) throw prohibido("Registro público solo para clientes");
        return UsuarioResponse.from(nuevo(r, Rol.CLIENTE));
    }
    @Transactional
    public UsuarioResumen crearInterno(UsuarioRequest r) {
        Rol rol = Rol.desde(r.tipoUsuario());
        if (rol == Rol.CLIENTE) throw prohibido("Los clientes deben crear su propia cuenta");
        return UsuarioResumen.from(nuevo(r, rol));
    }
    private Usuario nuevo(UsuarioRequest r, Rol rol) {
        String clave = r.contrasena();
        if (clave == null || clave.isBlank() || clave.length() < 12 || clave.length() > 64
                || clave.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("Usa entre 12 y 64 caracteres y como máximo 72 bytes", HttpStatus.BAD_REQUEST);
        }
        String correo = r.correo().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByCorreoIgnoreCase(correo)) {
            throw new BusinessException("El correo ya está registrado", HttpStatus.CONFLICT);
        }
        Usuario u = new Usuario();
        u.setNombre(r.nombre().trim());
        u.setApellidos(r.apellidos().trim());
        u.setCorreo(correo);
        u.setRol(rol);
        u.setContrasenaHash(passwordEncoder.encode(clave));
        return usuarioRepository.save(u);
    }
    @Transactional
    public UsuarioResumen actualizar(Long id, UsuarioRequest r) {
        Usuario u = buscarBloqueado(id);
        if (u.getRol() == Rol.CLIENTE) throw prohibido("No se pueden editar los datos de un cliente desde administración");
        if (Rol.desde(r.tipoUsuario()) != u.getRol() || !u.getCorreo().equalsIgnoreCase(r.correo().trim())
                || r.contrasena() != null) {
            throw prohibido("El correo, el rol y la contraseña no se cambian desde esta vista");
        }
        u.setNombre(r.nombre().trim());
        u.setApellidos(r.apellidos().trim());
        return UsuarioResumen.from(usuarioRepository.save(u));
    }
    @Transactional
    public UsuarioResumen cambiarBloqueo(Long id, boolean bloqueado) {
        Usuario u = buscarBloqueado(id);
        if (u.getRol() == Rol.ADMINISTRADOR) throw prohibido("No se puede bloquear una cuenta administradora desde el panel");
        u.cambiarBloqueo(bloqueado);
        return UsuarioResumen.from(usuarioRepository.save(u));
    }
    // La eliminación de datos debe utilizar un procedimiento separado y autorizado.
    public void eliminar(Long id) { throw prohibido("La eliminación de cuentas no está disponible desde administración"); }
    private Usuario buscarBloqueado(Long id) {
        return usuarioRepository.buscarParaAdministrar(id).orElseThrow(() -> noEncontrado(id));
    }
    private static ResourceNotFoundException noEncontrado(Long id) {
        return new ResourceNotFoundException("Usuario no encontrado: " + id);
    }
    private static BusinessException prohibido(String mensaje) {
        return new BusinessException(mensaje, HttpStatus.FORBIDDEN);
    }
}
