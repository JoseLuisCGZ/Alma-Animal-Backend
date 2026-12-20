package com.almaanimal.api.service;

import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.TokenCorreo;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CuentaCorreoServiceTest {
    private UsuarioRepository usuarios;
    private JdbcTemplate db;
    private PasswordEncoder encoder;
    private CuentaCorreoService servicio;
    private final String token=TokenCorreo.generar();
    private final String clave="una-clave-de-prueba-123";
    @BeforeEach @SuppressWarnings("unchecked") void preparar() {
        usuarios=mock(UsuarioRepository.class); db=mock(JdbcTemplate.class); encoder=mock(PasswordEncoder.class);
        ObjectProvider<JavaMailSender> correo=mock(ObjectProvider.class);
        when(correo.getIfAvailable()).thenReturn(mock(JavaMailSender.class));
        PlatformTransactionManager tm=mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(i->new SimpleTransactionStatus());
        MockEnvironment entorno=new MockEnvironment(); entorno.setActiveProfiles("local");
        servicio=new CuentaCorreoService(usuarios,db,encoder,correo,tm,entorno,true,
                "http://localhost:5173","remitente@example.com","cliente@example.com");
        when(encoder.encode(clave)).thenReturn("hash-nuevo");
    }
    @AfterEach void cerrar(){servicio.cerrar();}
    private Usuario cliente(){Usuario u=new Usuario();u.setId(1L);u.setRol(Rol.CLIENTE);u.setCorreo("cliente@example.com");return u;}
    private void existente(Usuario u){
        when(db.queryForList("SELECT usuario_id FROM recuperaciones_cuenta WHERE token_hash=?",Long.class,TokenCorreo.hash(token))).thenReturn(List.of(1L));
        when(usuarios.buscarParaAdministrar(1L)).thenReturn(Optional.of(u));
    }
    private void vigente(Usuario u){
        when(db.queryForList("SELECT usuario_id FROM recuperaciones_cuenta WHERE usuario_id=? AND token_hash=? AND version_sesion=? AND expira_utc>UTC_TIMESTAMP(6) FOR UPDATE",Long.class,1L,TokenCorreo.hash(token),u.getVersionSesion())).thenReturn(List.of(1L));
        when(db.update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=? AND token_hash=?",1L,TokenCorreo.hash(token))).thenReturn(1);
    }
    @Test void confirmaEInvalidaSesion(){Usuario u=cliente();existente(u);vigente(u);servicio.confirmar(token,clave);assertTrue(u.isCorreoVerificado());assertEquals(1,u.getVersionSesion());assertEquals("hash-nuevo",u.getContrasenaHash());verify(usuarios).saveAndFlush(u);verify(db).update("DELETE FROM recuperaciones_cuenta WHERE usuario_id=?",1L);}
    @Test void noConfirmaTokenVencido(){Usuario u=cliente();existente(u);assertThrows(BusinessException.class,()->servicio.confirmar(token,clave));assertFalse(u.isCorreoVerificado());verify(usuarios,never()).saveAndFlush(any());}
    @Test void noConfirmaCuentaBloqueada(){Usuario u=cliente();u.cambiarBloqueo(true);existente(u);assertThrows(BusinessException.class,()->servicio.confirmar(token,clave));verify(usuarios,never()).saveAndFlush(any());}
    @Test void noRecuperaAdministrador(){Usuario u=cliente();u.setRol(Rol.ADMINISTRADOR);existente(u);assertThrows(BusinessException.class,()->servicio.confirmar(token,clave));verify(usuarios,never()).saveAndFlush(any());}
    @Test void registroLocalNoEnviaATerceros(){assertThrows(BusinessException.class,()->servicio.validarRegistro("otro@example.com"));assertDoesNotThrow(()->servicio.validarRegistro("cliente@example.com"));}
}
