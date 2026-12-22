package com.almaanimal.api.service;
import com.almaanimal.api.dto.LoginRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.BadCredentialsException;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class MfaLoginTest {
 @Test void equipoNoRecibeTokenSinMfa() {
  var repo=mock(UsuarioRepository.class);var encoder=mock(PasswordEncoder.class);var mfa=mock(MfaEquipoService.class);
  var jwt=new JwtService("clave-de-prueba-con-mas-de-treinta-y-dos-caracteres-123",30);
  var auth=new AuthService(repo,encoder,jwt,mock(UsuarioService.class),mfa);
  Usuario u=new Usuario();u.setId(7L);u.setCorreo("demo@example.com");u.setRol(Rol.ADMINISTRADOR);u.setContrasenaHash("hash");
  when(repo.findByCorreoIgnoreCase(u.getCorreo())).thenReturn(Optional.of(u));when(encoder.matches("clave","hash")).thenReturn(true);
  when(mfa.verificar(u,null)).thenReturn(MfaEquipoService.Resultado.REQUERIDO);
  assertEquals("MFA_REQUERIDO",assertThrows(BusinessException.class,()->auth.login(new LoginRequest(u.getCorreo(),"clave"))).getMessage());
  assertThrows(BadCredentialsException.class,()->jwt.generar(u));
  when(mfa.verificar(u,"000000")).thenReturn(MfaEquipoService.Resultado.INVALIDO);
  assertThrows(BadCredentialsException.class,()->auth.login(new LoginRequest(u.getCorreo(),"clave","000000")));
  when(mfa.verificar(u,"123456")).thenReturn(MfaEquipoService.Resultado.OK);
  var claims=jwt.leer(auth.login(new LoginRequest(u.getCorreo(),"clave","123456")).token());
  assertTrue(JwtService.sesionVigente(u,claims));assertEquals(true,claims.get("mfa"));
  assertEquals(true,jwt.leer(jwt.renovar(u,claims)).get("mfa"));
 }
 @Test void tokenAnteriorSinMfaNoAutorizaEquipo(){
  var u=new Usuario();u.setRol(Rol.VENDEDOR);var c=mock(io.jsonwebtoken.Claims.class);
  assertFalse(JwtService.sesionVigente(u,c));
 }
}
