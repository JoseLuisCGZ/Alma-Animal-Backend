package com.almaanimal.api.service;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class RevocacionCookieTest {
    @Test void cerrarRevocaTokenYNoRevocaNuevaSesionConTokenViejo() {
        Usuario u=new Usuario();u.setId(7L);u.setCorreo("demo@example.com");u.marcarCorreoVerificado();
        var repo=mock(UsuarioRepository.class);when(repo.buscarParaAdministrar(7L)).thenReturn(Optional.of(u));
        var jwt=new JwtService("clave-de-prueba-con-mas-de-treinta-y-dos-caracteres-123",30);
        var auth=new AuthService(repo,mock(PasswordEncoder.class),jwt,mock(UsuarioService.class),mock(MfaEquipoService.class));
        String viejo=jwt.generar(u);auth.cerrarSesiones(viejo);
        assertFalse(JwtService.sesionVigente(u,jwt.leer(viejo)));
        String nuevo=jwt.generar(u);auth.cerrarSesiones(viejo);
        assertTrue(JwtService.sesionVigente(u,jwt.leer(nuevo)));
    }
}
