package com.almaanimal.api.security;

import com.almaanimal.api.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Limite por titular, adicional al limite por IP. Estado local acotado. */
@Component
public class LimiteClavePerfil {
    private final LimiteAutenticacion limite = new LimiteAutenticacion();
    public void comprobar(Long id) {
        if (limite.segundosEspera("cuenta:" + id, LimiteAutenticacion.Operacion.CLAVE) != 0)
            throw new BusinessException("Demasiados intentos de cambio de contraseña. Espera diez minutos.",
                    HttpStatus.TOO_MANY_REQUESTS);
    }
}
