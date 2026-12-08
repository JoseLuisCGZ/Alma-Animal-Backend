package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MercadoPagoPruebaControllerTest {
    @Test void rechazaClienteAntesDeLlamarMercadoPago() {
        var servicio = mock(MercadoPagoPruebaService.class);
        var controlador = new MercadoPagoPruebaController(servicio);
        var auth = new UsernamePasswordAuthenticationToken("cliente", null, AuthorityUtils.createAuthorityList("ROLE_CLIENTE"));
        assertThrows(BusinessException.class, () -> controlador.crear(new MercadoPagoPruebaController.Intento(UUID.randomUUID()),auth));
        assertThrows(BusinessException.class, () -> controlador.consultar("ORDTST1234567890",auth));
        verifyNoInteractions(servicio);
    }
}
