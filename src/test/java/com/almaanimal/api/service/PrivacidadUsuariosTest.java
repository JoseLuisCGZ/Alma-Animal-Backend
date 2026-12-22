package com.almaanimal.api.service;

import com.almaanimal.api.dto.*;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PrivacidadUsuariosTest {
    private UsuarioRepository repo;
    private PasswordEncoder encoder;
    private UsuarioService servicio;
    private static final String CLAVE = "clave-de-prueba-123";
    @BeforeEach void preparar() {
        repo = mock(UsuarioRepository.class);
        encoder = mock(PasswordEncoder.class);
        servicio = new UsuarioService(repo, encoder);
    }
    private Usuario usuario(Rol rol) {
        Usuario u = new Usuario();
        u.setId(1L); u.setRol(rol); u.setCorreo("demo@example.com");
        u.setNombre("Demo"); u.setApellidos("Prueba");
        u.setRun("111111111"); u.setFechaNacimiento(LocalDate.of(2000,1,1));
        u.setDireccion("Direccion ficticia"); u.setTelefono("123456789");
        u.setContrasenaHash("hash-demo"); u.setGoogleSub("sub-demo");
        return u;
    }
    @Test void registroSinRunNiDespachoEsValido() {
        try(var factory = Validation.buildDefaultValidatorFactory()) {
            var v = factory.getValidator();
            assertTrue(v.validate(new RegistroRequest("Demo","Prueba","demo@example.com",CLAVE)).isEmpty());
            assertTrue(v.validate(new GoogleRegistroRequest("token-demo","Demo","Prueba")).isEmpty());
            assertFalse(v.validate(new RegistroRequest("Demo","Prueba","demo@example.com","123456")).isEmpty());
        }
    }
    @Test void creaClienteSinDatosAdicionales() {
        when(encoder.encode(CLAVE)).thenReturn("hash");
        when(repo.save(any(Usuario.class))).thenAnswer(i -> {
            Usuario u = i.getArgument(0); u.setId(2L);
            assertNull(u.getRun()); assertNull(u.getFechaNacimiento()); assertNull(u.getDireccion());
            assertNull(u.getTelefono()); assertEquals(Rol.CLIENTE,u.getRol()); assertEquals("hash",u.getContrasenaHash());
            return u;
        });
        assertEquals("Cliente", servicio.crear(new UsuarioRequest("Demo","Prueba","demo@example.com",CLAVE,"Cliente")).tipoUsuario());
    }
    @Test void registroNoCreaAdministrador() {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(BusinessException.class, () -> servicio.crear(new UsuarioRequest("Demo","Prueba","demo@example.com",CLAVE,"Administrador"))).getStatus());
        verifyNoInteractions(repo,encoder);
    }
    @Test void adminNoCreaClientesEnSuNombre() {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(BusinessException.class, () -> servicio.crearInterno(new UsuarioRequest("Demo","Prueba","demo@example.com",CLAVE,"Cliente"))).getStatus());
        verifyNoInteractions(repo,encoder);
    }
    @Test void adminNoModificaCliente() {
        Usuario u = usuario(Rol.CLIENTE);
        when(repo.buscarParaAdministrar(1L)).thenReturn(Optional.of(u));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(BusinessException.class, () -> servicio.actualizar(1L,new UsuarioRequest("Modificado","Prueba","otro@example.com",null,"Cliente"))).getStatus());
        assertEquals("Demo",u.getNombre()); verify(repo,never()).save(any());
    }
    @Test void adminNoPuedeEliminarCuenta() {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(BusinessException.class, () -> servicio.eliminar(1L)).getStatus());
        verifyNoInteractions(repo);
    }
    @Test void listadoNoEntregaDatosPrivados() throws Exception {
        when(repo.findAll()).thenReturn(List.of(usuario(Rol.CLIENTE)));
        var json = new ObjectMapper().valueToTree(servicio.listar().getFirst());
        assertEquals("demo@example.com",json.get("correo").asText());
        for (String campo : List.of("run","fechaNacimiento","direccion","telefono","contrasenaHash","googleSub")) assertFalse(json.has(campo), campo);
    }
    @Test void sesionPropiaNoDevuelveRunNiFecha() {
        var respuesta = UsuarioResponse.from(usuario(Rol.CLIENTE));
        assertNull(respuesta.run()); assertNull(respuesta.fechaNacimiento());
    }
    @Test void bloqueoNoEliminaYVersionCambiaSoloSiCambiaEstado() {
        Usuario u = usuario(Rol.CLIENTE);
        when(repo.buscarParaAdministrar(1L)).thenReturn(Optional.of(u));
        when(repo.save(u)).thenReturn(u);
        assertTrue(servicio.cambiarBloqueo(1L,true).bloqueado());
        assertEquals(1,u.getVersionSesion());
        servicio.cambiarBloqueo(1L,true); assertEquals(1,u.getVersionSesion());
        assertFalse(servicio.cambiarBloqueo(1L,false).bloqueado());
        assertEquals(2,u.getVersionSesion());
        verify(repo,never()).delete(any());
    }
    @Test void adminNoPuedeBloquearAdministrador() {
        when(repo.buscarParaAdministrar(1L)).thenReturn(Optional.of(usuario(Rol.ADMINISTRADOR)));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(BusinessException.class, () -> servicio.cambiarBloqueo(1L,true)).getStatus());
        verify(repo,never()).save(any());
    }
    @Test void noCambiaRolCorreoNiClaveDeUnaCuentaExistente() {
        Usuario u=usuario(Rol.VENDEDOR);
        when(repo.buscarParaAdministrar(1L)).thenReturn(Optional.of(u));
        assertThrows(BusinessException.class, () -> servicio.actualizar(1L,new UsuarioRequest("Demo","Prueba",u.getCorreo(),null,"Administrador")));
        assertThrows(BusinessException.class, () -> servicio.actualizar(1L,new UsuarioRequest("Demo","Prueba","otro@example.com",null,"Vendedor")));
        assertThrows(BusinessException.class, () -> servicio.actualizar(1L,new UsuarioRequest("Demo","Prueba",u.getCorreo(),CLAVE,"Vendedor")));
        verify(repo,never()).save(any());
    }
    @Test void loginDeCuentaBloqueadaNoEntregaToken() {
        Usuario u = usuario(Rol.CLIENTE); u.cambiarBloqueo(true);
        when(repo.findByCorreoIgnoreCase(u.getCorreo())).thenReturn(Optional.of(u));
        JwtService jwt=mock(JwtService.class);
        AuthService auth=new AuthService(repo,encoder,jwt,servicio,mock(MfaEquipoService.class));
        assertThrows(BadCredentialsException.class, () -> auth.login(new LoginRequest(u.getCorreo(),CLAVE)));
        verifyNoInteractions(jwt);
    }
}
