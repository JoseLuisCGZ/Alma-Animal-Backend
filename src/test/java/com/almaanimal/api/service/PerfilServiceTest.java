package com.almaanimal.api.service;

import com.almaanimal.api.dto.*;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.security.LimiteClavePerfil;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PerfilServiceTest {
    private final UsuarioRepository repo = mock(UsuarioRepository.class);
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final JwtService jwt = new JwtService("material-de-prueba-".repeat(3), 60);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final LimiteClavePerfil limite = mock(LimiteClavePerfil.class);
    private final PerfilService servicio = new PerfilService(repo, jwt, encoder, limite, db);
    private final Usuario u = new Usuario();
    private String token;
    private final String anterior = "anterior de prueba";
    private final String nueva = "nueva de prueba";

    @BeforeEach void preparar() {
        u.setId(7L); u.setNombre("Ana"); u.setApellidos("Demo"); u.setCorreo("ana@example.com");
        u.setRol(Rol.CLIENTE); u.marcarCorreoVerificado(); u.setContrasenaHash(encoder.encode(anterior));
        token = jwt.generar(u);
        when(repo.buscarParaAdministrar(7L)).thenReturn(Optional.of(u));
        when(repo.saveAndFlush(u)).thenReturn(u);
    }
    @Test void eliminaTitularSinPedidosAbiertos() {
        when(db.queryForObject(anyString(), eq(Integer.class), eq(7L))).thenReturn(0);
        servicio.eliminarCuenta(token, new EliminarCuentaRequest(anterior, "ELIMINAR"));
        verify(limite).comprobar(7L);
        verify(db).update("UPDATE pedidos SET usuario_id=NULL WHERE usuario_id=?", 7L);
        verify(db).update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=?", 7L);
        verify(db).update("DELETE FROM registros_pendientes WHERE correo=?", "ana@example.com");
        verify(repo).delete(u); verify(repo).flush();
    }
    @Test void noEliminaConPedidosOPagosPendientes() {
        when(db.queryForObject(anyString(), eq(Integer.class), eq(7L))).thenReturn(1);
        var e = assertThrows(BusinessException.class, () -> servicio.eliminarCuenta(token, new EliminarCuentaRequest(anterior, "ELIMINAR")));
        assertEquals(HttpStatus.CONFLICT, e.getStatus());
        verify(repo, never()).delete(any()); verify(db, never()).update(anyString(), any(Object[].class));
    }
    @Test void noEliminaConClaveIncorrecta() {
        var e = assertThrows(BusinessException.class, () -> servicio.eliminarCuenta(token, new EliminarCuentaRequest("incorrecta", "ELIMINAR")));
        assertEquals(HttpStatus.FORBIDDEN, e.getStatus()); verify(repo, never()).delete(any()); verifyNoInteractions(db);
    }
    @Test void noEliminaSinConfirmacionExplicita() {
        assertThrows(BusinessException.class, () -> servicio.eliminarCuenta(token, new EliminarCuentaRequest(anterior, "SI")));
        verify(repo, never()).delete(any()); verifyNoInteractions(db);
    }
    @Test void tokenAnteriorNoEliminaCuenta() {
        u.revocarSesiones();
        assertThrows(BadCredentialsException.class, () -> servicio.eliminarCuenta(token, new EliminarCuentaRequest(anterior, "ELIMINAR")));
        verify(repo, never()).delete(any()); verifyNoInteractions(db);
    }
    @Test void equipoNoPuedeEliminarsePorFlujoCliente() {
        u.setRol(Rol.ADMINISTRADOR);
        var e = assertThrows(BusinessException.class, () -> servicio.eliminarCuenta(jwt.generarEquipoVerificado(u), new EliminarCuentaRequest(anterior, "ELIMINAR")));
        assertEquals(HttpStatus.FORBIDDEN, e.getStatus()); verify(repo, never()).delete(any()); verifyNoInteractions(db);
    }
    @Test void modificaSoloDatosPropios() {
        String hash = u.getContrasenaHash();
        var r = servicio.actualizar(token, new PerfilRequest(" Ana María ", " Demo ", "+56 9 1234 5678", "metropolitana", "Santiago", "Dirección de prueba"));
        assertEquals("Ana María", r.nombre()); assertEquals("metropolitana", r.region());
        assertEquals("ana@example.com", r.correo()); assertEquals("Cliente", r.tipoUsuario());
        assertEquals(hash, u.getContrasenaHash()); assertEquals(0L, u.getVersionSesion());
    }
    @Test void permiteQuitarDireccionYTelefono() {
        u.setRegion("valparaiso"); u.setComuna("El Quisco"); u.setDireccion("Demo"); u.setTelefono("123456789");
        var r = servicio.actualizar(token, new PerfilRequest("Ana", "Demo", "", "", "", ""));
        assertNull(r.region()); assertNull(r.comuna()); assertNull(r.direccion()); assertNull(r.telefono());
    }
    @Test void rechazaComunaDeOtraRegion() {
        assertThrows(BusinessException.class, () -> servicio.actualizar(token, new PerfilRequest("Ana", "Demo", null, "metropolitana", "El Quisco", "Demo")));
        verify(repo, never()).saveAndFlush(any());
    }
    @Test void rechazaDireccionIncompleta() {
        assertThrows(BusinessException.class, () -> servicio.actualizar(token, new PerfilRequest("Ana", "Demo", null, "metropolitana", "Santiago", "")));
        verify(repo, never()).saveAndFlush(any());
    }
    @Test void tokenRevocadoNoEdita() {
        u.revocarSesiones();
        assertThrows(BadCredentialsException.class, () -> servicio.actualizar(token, new PerfilRequest("Otro", "Demo", null, null, null, null)));
        assertEquals("Ana", u.getNombre()); verify(repo, never()).saveAndFlush(any());
    }
    @Test void equipoNoUsaFlujoDeCliente() {
        u.setRol(Rol.ADMINISTRADOR);
        String equipo = jwt.generarEquipoVerificado(u);
        var e = assertThrows(BusinessException.class, () -> servicio.actualizar(equipo, new PerfilRequest("Otro", "Demo", null, null, null, null)));
        assertEquals(HttpStatus.FORBIDDEN, e.getStatus()); verify(repo, never()).saveAndFlush(any());
    }
    @Test void claveIncorrectaNoRevocaSesion() {
        String hash = u.getContrasenaHash();
        var e = assertThrows(BusinessException.class, () -> servicio.cambiarClave(token, new CambioClavePerfilRequest("incorrecta", nueva)));
        assertEquals(HttpStatus.FORBIDDEN, e.getStatus()); assertEquals(hash, u.getContrasenaHash());
        assertEquals(0L, u.getVersionSesion()); verifyNoInteractions(db);
        verify(limite).comprobar(7L);
    }
    @Test void rechazaClaveConMasDe72Bytes() {
        assertThrows(BusinessException.class, () -> servicio.cambiarClave(token, new CambioClavePerfilRequest(anterior, "ñ".repeat(40))));
        verify(repo, never()).saveAndFlush(any()); verifyNoInteractions(db);
    }
    @Test void cambiaClaveYRevocaTodosLosTokensAnteriores() {
        servicio.cambiarClave(token, new CambioClavePerfilRequest(anterior, nueva));
        assertTrue(encoder.matches(nueva, u.getContrasenaHash())); assertFalse(encoder.matches(anterior, u.getContrasenaHash()));
        assertEquals(1L, u.getVersionSesion()); assertFalse(JwtService.sesionVigente(u, jwt.leer(token)));
        verify(db).update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=?", 7L);
        assertThrows(BadCredentialsException.class, () -> servicio.cambiarClave(token, new CambioClavePerfilRequest(nueva, anterior)));
    }
}
