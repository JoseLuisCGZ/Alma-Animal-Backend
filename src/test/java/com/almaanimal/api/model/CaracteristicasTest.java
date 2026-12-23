package com.almaanimal.api.model;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.almaanimal.api.exception.BusinessException;
import static org.junit.jupiter.api.Assertions.*;

class CaracteristicasTest {
    private final Caracteristicas.Definicion peso = new Caracteristicas.Definicion("peso", "Peso", "NUMERO", "kg", true);
    private final Caracteristicas.Definicion largo = new Caracteristicas.Definicion("largo", "Largo", "NUMERO", "cm", false);
    @Test void normalizaNumeroYUsaMetadatosDelServidor() {
        var r = Caracteristicas.validarValores(List.of(peso), List.of(new Caracteristicas.Valor("peso", "Falso", "g", "1.20")));
        assertEquals(new Caracteristicas.Valor("peso", "Peso", "kg", "1.2"), r.getFirst());
    }
    @Test void rechazaCampoObligatorioVacio() {
        assertThrows(BusinessException.class, () -> Caracteristicas.validarValores(List.of(peso), List.of()));
    }
    @Test void rechazaCamposDesconocidos() {
        assertThrows(BusinessException.class, () -> Caracteristicas.validarValores(List.of(peso), List.of(new Caracteristicas.Valor("otro", null, null, "1"))));
    }
    @Test void rechazaNumeroInvalido() {
        assertThrows(BusinessException.class, () -> Caracteristicas.validarValores(List.of(peso), List.of(new Caracteristicas.Valor("peso", null, null, "NaN"))));
    }
    @Test void rechazaDefinicionesDuplicadas() {
        assertThrows(BusinessException.class, () -> Caracteristicas.validarDefiniciones(List.of(peso, peso)));
    }
    @Test void protegeDefinicionesUsadas() {
        assertTrue(Caracteristicas.cambioCompatible(List.of(peso), List.of(peso, largo)));
        assertFalse(Caracteristicas.cambioCompatible(List.of(peso), List.of(largo)));
        assertFalse(Caracteristicas.cambioCompatible(List.of(largo), List.of(largo, peso)));
    }
    @Test void conservaDatosEnJson() {
        assertEquals(List.of(peso, largo), Caracteristicas.definiciones(Caracteristicas.escribir(List.of(peso, largo))));
        assertTrue(Caracteristicas.valores(null).isEmpty());
    }
}
