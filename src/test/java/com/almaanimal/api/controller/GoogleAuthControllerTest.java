package com.almaanimal.api.controller;

import com.almaanimal.api.dto.GoogleLoginRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import com.almaanimal.api.service.GoogleRegistroService;
import com.almaanimal.api.service.GoogleTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

class GoogleAuthControllerTest {
    private GoogleTokenService google;
    private UsuarioRepository usuarios;
    private JwtService jwt;
    private PasswordEncoder encoder;
    private GoogleAuthController controlador;
    private GoogleRegistroService registro;
    private final GoogleLoginRequest solicitud = new GoogleLoginRequest("token-de-prueba");

    @BeforeEach void preparar() {
        google = mock(GoogleTokenService.class);
        usuarios = mock(UsuarioRepository.class);
        jwt = mock(JwtService.class);
        encoder = mock(PasswordEncoder.class);
        registro = mock(GoogleRegistroService.class);
        controlador = new GoogleAuthController(google, registro, usuarios, jwt, encoder);
        when(google.verificar("token-de-prueba")).thenReturn(new GoogleTokenService.Identidad("sub-demo", "demo@example.com"));
    }

    private Usuario clienteSinVinculo() {
        Usuario u = new Usuario(); u.setId(1L); u.setRol(Rol.CLIENTE); u.marcarCorreoVerificado();
        u.setCorreo("demo@example.com"); u.setContrasenaHash("hash-demo");
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.empty());
        when(usuarios.buscarCorreoParaVincular("demo@example.com")).thenReturn(Optional.of(u));
        return u;
    }
    @Test void noVinculaPorCorreo() {
        Usuario u = clienteSinVinculo();
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        assertNull(u.getGoogleSub());
        verify(usuarios, never()).saveAndFlush(any());
        verifyNoInteractions(jwt);
    }
    @Test void vinculaConContrasenaCorrecta() {
        Usuario u = clienteSinVinculo();
        when(encoder.matches("clave-demo", "hash-demo")).thenReturn(true);
        when(jwt.generar(u)).thenReturn("jwt-demo");
        assertNotNull(controlador.iniciarSesion(new GoogleLoginRequest("token-de-prueba", "clave-demo")));
        assertEquals("sub-demo", u.getGoogleSub());
        verify(usuarios).saveAndFlush(u);
    }
    @Test void noVinculaConContrasenaIncorrecta() {
        Usuario u = clienteSinVinculo();
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(new GoogleLoginRequest("token-de-prueba", "incorrecta")));
        assertNull(u.getGoogleSub());
        verify(usuarios, never()).saveAndFlush(any());
        verifyNoInteractions(jwt);
    }
    @Test void noSobrescribeOtroSub() {
        Usuario u = clienteSinVinculo(); u.setGoogleSub("otro-sub");
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(new GoogleLoginRequest("token-de-prueba", "clave-demo")));
        assertEquals("otro-sub", u.getGoogleSub());
        verify(usuarios, never()).saveAndFlush(any());
        verifyNoInteractions(jwt, encoder);
    }
    @Test void noVinculaAdministradorExistente() {
        Usuario u = clienteSinVinculo(); u.setRol(Rol.ADMINISTRADOR);
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(new GoogleLoginRequest("token-de-prueba", "clave-demo")));
        assertNull(u.getGoogleSub());
        verify(usuarios, never()).saveAndFlush(any());
        verifyNoInteractions(jwt, encoder);
    }
    @Test void correoNuevoConPerfilVerificadoCreaCuentaAutomaticamente() {
        when(google.verificar("token-de-prueba")).thenReturn(new GoogleTokenService.Identidad("sub-demo", "demo@example.com", " Ana ", " Pérez "));
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.empty());
        when(usuarios.buscarCorreoParaVincular("demo@example.com")).thenReturn(Optional.empty());
        var solicitudRegistro = new com.almaanimal.api.dto.GoogleRegistroRequest("token-de-prueba", "Ana", "Pérez");
        var respuesta = new com.almaanimal.api.dto.AuthResponse("jwt-demo", null);
        when(registro.registrar(solicitudRegistro)).thenReturn(respuesta);
        assertSame(respuesta, controlador.iniciarSesion(solicitud));
        verify(registro).registrar(solicitudRegistro);
        verifyNoInteractions(encoder);
    }
    @Test void perfilCompletoNoVinculaCuentaExistenteSinClave() {
        clienteSinVinculo();
        when(google.verificar("token-de-prueba")).thenReturn(new GoogleTokenService.Identidad("sub-demo", "demo@example.com", "Ana", "Pérez"));
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        verifyNoInteractions(registro, jwt);
    }
    @Test void correoNuevoNoCreaCuentaSinRegistro() {
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.empty());
        when(usuarios.buscarCorreoParaVincular("demo@example.com")).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        verify(usuarios, never()).saveAndFlush(any());
        verifyNoInteractions(jwt);
    }

    @Test void rechazaAdministradorVinculado() {
        Usuario u = new Usuario(); u.setRol(Rol.ADMINISTRADOR); u.setCorreo("demo@example.com");
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.of(u));
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        verifyNoInteractions(jwt);
    }

    @Test void rechazaVendedorVinculado() {
        Usuario u = new Usuario(); u.setRol(Rol.VENDEDOR); u.setCorreo("demo@example.com");
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.of(u));
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        verifyNoInteractions(jwt);
    }

    @Test void rechazaCorreoCambiado() {
        Usuario u = new Usuario(); u.setRol(Rol.CLIENTE); u.marcarCorreoVerificado(); u.setCorreo("otro@example.com");
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.of(u));
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        verifyNoInteractions(jwt);
    }

    @Test void permiteClienteVinculado() {
        Usuario u = new Usuario(); u.setId(1L); u.setRol(Rol.CLIENTE); u.marcarCorreoVerificado(); u.setCorreo("demo@example.com");
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.of(u));
        when(jwt.generar(u)).thenReturn("jwt-demo");
        assertNotNull(controlador.iniciarSesion(solicitud));
        verify(jwt).generar(u);
    }
}
