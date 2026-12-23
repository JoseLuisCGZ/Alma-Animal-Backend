package com.almaanimal.api.model;
import com.almaanimal.api.exception.BusinessException;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.almaanimal.api.model.VariantesBorrador.*;

class InventarioVariantesTest {
    private static final String AZUL = InventarioVariantes.id("Azul", "M");
    private static final String NEGRO = InventarioVariantes.id("Negro", "M");
    private Producto producto(boolean activoNegro) {
        Producto p = new Producto(); p.setNombre("Cama");
        p.setVariantesBorrador(validar(new Config(true,true,List.of(new Color("Azul","#345678"),new Color("Negro","#222222")),List.of("M"),List.of(new Item("Azul","M",5,true),new Item("Negro","M",2,activoNegro)))));
        p.setStock(activoNegro ? 7 : 5);
        return p;
    }
    private int stock(Producto p, String color) {return p.getVariantesBorrador().items().stream().filter(i->i.color().equals(color)).findFirst().orElseThrow().stock();}
    @Test void reservaSoloCombinacionElegida() {
        Producto p=producto(true); InventarioVariantes.reservar(p,AZUL,3);
        assertEquals(2,stock(p,"Azul")); assertEquals(2,stock(p,"Negro")); assertEquals(4,p.getStock());
    }
    @Test void reponeCombinacionOriginal() {
        Producto p=producto(true); InventarioVariantes.reservar(p,NEGRO,2); InventarioVariantes.reponer(p,NEGRO,2);
        assertEquals(5,stock(p,"Azul")); assertEquals(2,stock(p,"Negro")); assertEquals(7,p.getStock());
    }
    @Test void rechazaStockInsuficienteAunqueTotalAlcance() {
        Producto p=producto(true); assertThrows(BusinessException.class,()->InventarioVariantes.reservar(p,NEGRO,3)); assertEquals(7,p.getStock());
    }
    @Test void exigeVarianteValida() {
        Producto p=producto(true); assertThrows(BusinessException.class,()->InventarioVariantes.reservar(p,null,1));
        assertThrows(BusinessException.class,()->InventarioVariantes.reservar(p,"0".repeat(64),1));
    }
    @Test void noVendeInactivaPeroPermiteReposicion() {
        Producto p=producto(false); assertThrows(BusinessException.class,()->InventarioVariantes.reservar(p,NEGRO,1));
        InventarioVariantes.reponer(p,NEGRO,1); assertEquals(3,stock(p,"Negro")); assertEquals(5,p.getStock());
    }
    @Test void productoNormalConservaComportamiento() {
        Producto p=new Producto();p.setStock(5); InventarioVariantes.reservar(p,null,2); InventarioVariantes.reponer(p,null,2);
        assertEquals(5,p.getStock()); assertThrows(BusinessException.class,()->InventarioVariantes.reservar(p,AZUL,1));
    }
    @Test void identificadoresDistinguenCombinaciones() {
        assertNotEquals(InventarioVariantes.id("A:B","C"),InventarioVariantes.id("A","B:C"));
        assertNotEquals(AZUL,NEGRO); assertEquals(AZUL,InventarioVariantes.id("Azul","M"));
    }
    @Test void rechazaStockGeneralDescuadrado() {
        Producto p=producto(true);p.setStock(8);assertThrows(BusinessException.class,()->InventarioVariantes.reservar(p,AZUL,1));
    }
}
