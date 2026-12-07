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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

class GoogleAuthControllerTest {
    private GoogleTokenService google;
    private UsuarioRepository usuarios;
    private JwtService jwt;
    private GoogleAuthController controlador;
    private final GoogleLoginRequest solicitud = new GoogleLoginRequest("token-de-prueba");

    @BeforeEach void preparar() {
        google = mock(GoogleTokenService.class);
        usuarios = mock(UsuarioRepository.class);
        jwt = mock(JwtService.class);
        controlador = new GoogleAuthController(google, mock(GoogleRegistroService.class), usuarios, jwt);
        when(google.verificar("token-de-prueba")).thenReturn(new GoogleTokenService.Identidad("sub-demo", "demo@example.com"));
    }

    @Test void noVinculaPorCorreo() {
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        verify(usuarios, never()).findByCorreoIgnoreCase(anyString());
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
        Usuario u = new Usuario(); u.setRol(Rol.CLIENTE); u.setCorreo("otro@example.com");
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.of(u));
        assertThrows(BusinessException.class, () -> controlador.iniciarSesion(solicitud));
        verifyNoInteractions(jwt);
    }

    @Test void permiteClienteVinculado() {
        Usuario u = new Usuario(); u.setId(1L); u.setRol(Rol.CLIENTE); u.setCorreo("demo@example.com");
        when(usuarios.findByGoogleSub("sub-demo")).thenReturn(Optional.of(u));
        when(jwt.generar(u)).thenReturn("jwt-demo");
        assertNotNull(controlador.iniciarSesion(solicitud));
        verify(jwt).generar(u);
    }
}
