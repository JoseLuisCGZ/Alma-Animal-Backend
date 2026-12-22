package com.almaanimal.api.security;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
class MfaCryptoTest {
 @Test void vectorRfc6238() throws Exception {
  byte[] s="12345678901234567890".getBytes(StandardCharsets.US_ASCII);
  assertEquals("287082",MfaCrypto.totp(s,1));
  assertEquals(1,MfaCrypto.pasoValido(s,"287082",1,-1));
  assertEquals(-1,MfaCrypto.pasoValido(s,"287082",1,1));
  assertEquals(-1,MfaCrypto.pasoValido(s,"287082",10,-1));
 }
 @Test void cifradoVinculadoAlUsuario() throws Exception {
  byte[] s=MfaCrypto.azar(20), k=MfaCrypto.azar(32);
  String c=MfaCrypto.cifrar(s,k,4);
  assertArrayEquals(s,MfaCrypto.descifrar(c,k,4));
  assertThrows(java.security.GeneralSecurityException.class,()->MfaCrypto.descifrar(c,k,5));
  assertThrows(java.security.GeneralSecurityException.class,()->MfaCrypto.descifrar(c,MfaCrypto.azar(32),4));
 }
 @Test void base32YRecuperacion() throws Exception {
  assertEquals("MZXW6",MfaCrypto.base32("foo".getBytes(StandardCharsets.US_ASCII)));
  assertNotEquals(MfaCrypto.hashRecuperacion("abc",1),MfaCrypto.hashRecuperacion("abc",2));
 }
}
