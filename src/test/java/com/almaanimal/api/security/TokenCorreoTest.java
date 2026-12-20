package com.almaanimal.api.security;

import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.model.Rol;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TokenCorreoTest {
    @Test void tokenAleatorioYHashEstable() {
        String a=TokenCorreo.generar(), b=TokenCorreo.generar();
        assertEquals(43,a.length()); assertNotEquals(a,b);
        assertEquals(64,TokenCorreo.hash(a).length());
        assertEquals(TokenCorreo.hash(a),TokenCorreo.hash(a));
        assertNotEquals(TokenCorreo.hash(a),TokenCorreo.hash(b));
        assertThrows(IllegalArgumentException.class,()->TokenCorreo.hash("incorrecto"));
    }
    @Test void clienteSinVerificarNoRecibeJwtYResetRevocaAnterior() {
        Usuario u=new Usuario(); u.setId(1L);u.setCorreo("demo@example.com");u.setRol(Rol.CLIENTE);
        JwtService jwt=new JwtService("clave-de-prueba-con-mas-de-treinta-y-dos-caracteres-123",30);
        assertFalse(u.accesoHabilitado());
        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,()->jwt.generar(u));
        u.establecerClaveVerificada("hash1");
        var anterior=jwt.leer(jwt.generar(u)); assertTrue(JwtService.sesionVigente(u,anterior));
        u.establecerClaveVerificada("hash2");
        assertFalse(JwtService.sesionVigente(u,anterior)); assertEquals("hash2",u.getContrasenaHash());
        u.cambiarBloqueo(true); assertFalse(u.accesoHabilitado());
    }
    @Test void cuentaEquipoConservaAccesoSinVerificacionEnEstaEtapa() {
        Usuario u=new Usuario(); u.setRol(Rol.ADMINISTRADOR); assertTrue(u.accesoHabilitado());
        u.cambiarBloqueo(true); assertFalse(u.accesoHabilitado());
    }
}
