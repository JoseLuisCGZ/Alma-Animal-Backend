package com.almaanimal.api.security;
import com.almaanimal.api.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
class LimiteClavePerfilTest {
    @Test void limitaPorCuentaSinBloquearOtra() {
        var l = new LimiteClavePerfil();
        for (int i = 0; i < 5; i++) l.comprobar(1L);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, assertThrows(BusinessException.class, () -> l.comprobar(1L)).getStatus());
        assertDoesNotThrow(() -> l.comprobar(2L));
    }
}
