package com.almaanimal.api.dto;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProductoRequestTest {

    private ProductoRequest producto(
            String precio,
            String precioAnterior
    ) {
        return new ProductoRequest(
                "Preparado de prueba",
                "Descripción de prueba",
                new BigDecimal(precio),
                precioAnterior == null
                        ? null
                        : new BigDecimal(precioAnterior),
                null,
                10,
                3,
                "Terapia floral",
                null,
                null,
                null,
                null,
                "Consultar al veterinario.",
                30,
                true,
                false
        );
    }

    private boolean esValido(ProductoRequest producto) {

        try (ValidatorFactory factory =
                     Validation.buildDefaultValidatorFactory()) {

            return factory.getValidator()
                    .validate(producto)
                    .isEmpty();
        }
    }

    @Test
    void aceptaPrecioEntero() {

        assertTrue(
                esValido(producto("8990", null))
        );
    }

    @Test
    void aceptaPrecioConCerosDecimales() {

        assertTrue(
                esValido(producto("8990.00", "9990.00"))
        );
    }

    @Test
    void rechazaPrecioFraccionario() {

        assertFalse(
                esValido(producto("8990.50", null))
        );
    }

    @Test
    void rechazaPrecioNegativo() {

        assertFalse(
                esValido(producto("-8990", null))
        );
    }

    @Test
    void rechazaPrecioAnteriorFraccionario() {

        assertFalse(
                esValido(producto("8990", "9990.50"))
        );
    }

    @Test
    void rechazaPrecioFueraDelLimite() {

        assertFalse(
                esValido(producto("10000000000", null))
        );
    }
}