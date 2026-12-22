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

    private ProductoRequest ficha(String tipo, Integer ml, String advertencia, String ingredientes) {
        return new ProductoRequest("Demo", "Descripción", new BigDecimal("12990"),
                null, null, 2, 1, "Otros productos", null, null, ingredientes, null,
                advertencia, ml, true, false, null, tipo, null, null, null);
    }

    @Test void accesorioSinVolumenNiAdvertenciaEsValido() {
        assertTrue(esValido(ficha("ACCESORIO", null, null, null)));
    }
    @Test void floralSinVolumenNoEsValido() {
        assertFalse(esValido(ficha("FLORAL", null, "Consultar al veterinario", null)));
    }
    @Test void floralSinAdvertenciaNoEsValido() {
        assertFalse(esValido(ficha("FLORAL", 30, " ", null)));
    }
    @Test void accesorioNoAceptaVolumenNiIngredientesFlorales() {
        assertFalse(esValido(ficha("ACCESORIO", 30, null, null)));
        assertFalse(esValido(ficha("ACCESORIO", null, null, "Demo")));
    }
    @Test void tipoDesconocidoNoEsValido() {
        assertFalse(esValido(ficha("OTRO", null, null, null)));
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