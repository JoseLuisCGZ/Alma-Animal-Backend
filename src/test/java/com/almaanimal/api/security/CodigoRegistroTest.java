package com.almaanimal.api.security;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CodigoRegistroTest {
    @Test void seisDigitosInclusoConCeros() { for(int i=0;i<1000;i++) assertTrue(CodigoRegistro.generar().matches("[0-9]{6}")); }
    @Test void vinculaCodigoAlDesafio() { String a=TokenCorreo.generar(), b=TokenCorreo.generar(); String hash=CodigoRegistro.hash(a,"000123");
        assertTrue(CodigoRegistro.coincide(a,"000123",hash)); assertFalse(CodigoRegistro.coincide(b,"000123",hash)); assertFalse(CodigoRegistro.coincide(a,"000124",hash)); }
    @Test void rechazaFormatosInvalidos() { assertThrows(IllegalArgumentException.class,()->CodigoRegistro.hash(TokenCorreo.generar(),"123")); assertThrows(IllegalArgumentException.class,()->CodigoRegistro.hash("invalido","123456")); }
}
