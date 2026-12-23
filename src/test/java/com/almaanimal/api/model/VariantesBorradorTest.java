package com.almaanimal.api.model;

import com.almaanimal.api.exception.BusinessException;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.almaanimal.api.model.VariantesBorrador.*;

class VariantesBorradorTest {
    private Config ejemplo(List<Item> items) {
        return new Config(true,true,List.of(new Color("Azul","#123abc")),List.of("M","L"),items);
    }
    @Test void conservaColoresTallasYStock() {
        Config c=validar(ejemplo(List.of(new Item("Azul","M",5,true),new Item("Azul","L",3,false))));
        assertEquals("#123ABC",c.colores().getFirst().hex());
        assertEquals(5,stockDisponible(c));
        assertEquals(c,leer(escribir(c)));
    }
    @Test void rechazaCombinacionesDuplicadas() {
        assertThrows(BusinessException.class,()->validar(ejemplo(List.of(new Item("Azul","M",5,true),new Item("Azul","M",3,true)))));
    }
    @Test void rechazaStockNegativo() {
        assertThrows(BusinessException.class,()->validar(ejemplo(List.of(new Item("Azul","M",-1,true),new Item("Azul","L",3,true)))));
    }
    @Test void rechazaConfiguracionIncompleta() {
        assertThrows(BusinessException.class,()->validar(ejemplo(List.of(new Item("Azul","M",1,true)))));
    }
    @Test void admiteProductoSinVariantes() {
        assertFalse(configurado(validar(vacio())));
        assertNull(escribir(vacio()));
        assertEquals(vacio(),leer(null));
    }
    @Test void rechazaColorInvalido() {
        assertThrows(BusinessException.class,()->validar(new Config(true,false,List.of(new Color("Rojo","red")),List.of(),List.of(new Item("Rojo","",1,true)))));
    }
}
