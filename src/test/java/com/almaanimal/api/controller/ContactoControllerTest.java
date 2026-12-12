package com.almaanimal.api.controller;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.validation.Validation;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ContactoControllerTest {
    @Test void guardaConsultaConParametros() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var c = new ContactoController(jdbc);
        var r = c.recibir(new ContactoController.Consulta(" Demo ", "demo@gmail.com", " Consulta "));
        assertEquals(201, r.getStatusCode().value());
        verify(jdbc).update(anyString(), eq("Demo"), eq("demo@gmail.com"), eq("Consulta"));
    }
    @Test void validaDominioYLargo() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var v = factory.getValidator();
            assertTrue(v.validate(new ContactoController.Consulta("Demo", "demo@gmail.com", "Consulta")).isEmpty());
            assertFalse(v.validate(new ContactoController.Consulta("Demo", "demo@example.com", "x".repeat(501))).isEmpty());
        }
    }
}
