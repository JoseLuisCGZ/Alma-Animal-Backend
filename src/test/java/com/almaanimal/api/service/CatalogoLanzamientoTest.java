package com.almaanimal.api.service;

import com.almaanimal.api.model.*;
import com.almaanimal.api.repository.*;
import com.almaanimal.api.exception.ResourceNotFoundException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogoLanzamientoTest {
    private Producto producto(String id, String tipo, String grupo, boolean activo, boolean categoriaActiva) {
        Categoria c=new Categoria(); c.setNombre(grupo); c.setGrupo(grupo); c.setActivo(categoriaActiva); c.setColor("#123456");
        Producto p=new Producto(); p.setId(id); p.setTipoProducto(tipo); p.setCategoria(c); p.setActivo(activo);
        return p;
    }
    @Test void soloListaFloralesValidosYNoBorraRegistros() {
        var repo=mock(ProductoRepository.class);
        var servicio=new ProductoService(repo,mock(CategoriaRepository.class));
        var productos=List.of(producto("floral","FLORAL","FLORAL",true,true),
                producto("cama","ACCESORIO","ACCESORIOS",true,true),producto("otro","ACCESORIO","OTROS",true,true),
                producto("oculto","FLORAL","FLORAL",false,true),producto("inactivo","FLORAL","FLORAL",true,false));
        when(repo.findAll()).thenReturn(productos);
        assertEquals(List.of("floral"),servicio.listar().stream().map(p->p.id()).toList());
        assertEquals(5,servicio.listarTodos().size());
        verify(repo,never()).delete(any(Producto.class));
    }
    @Test void detallePublicoBloqueadoPeroAdministracionConservada() {
        var repo=mock(ProductoRepository.class);
        var servicio=new ProductoService(repo,mock(CategoriaRepository.class));
        var p=producto("cama","ACCESORIO","ACCESORIOS",true,true);
        when(repo.findById("cama")).thenReturn(Optional.of(p));
        assertThrows(ResourceNotFoundException.class,()->servicio.obtener("cama"));
        assertEquals("cama",servicio.obtenerAdministrativo("cama").id());
    }
    @Test void devuelveColorVigenteDeCategoria() {
        var repo=mock(ProductoRepository.class);
        var servicio=new ProductoService(repo,mock(CategoriaRepository.class));
        var p=producto("floral","FLORAL","FLORAL",true,true);
        when(repo.findById("floral")).thenReturn(Optional.of(p));
        assertEquals("#123456",servicio.obtener("floral").colorCategoria());
        p.getCategoria().setColor(null);
        assertNull(servicio.obtener("floral").colorCategoria());
    }
    @Test void politicaTemporalNoModificaProducto() {
        var p=producto("cama","ACCESORIO","ACCESORIOS",true,true);
        assertFalse(CatalogoLanzamiento.productoVisible(p,true));
        assertTrue(CatalogoLanzamiento.productoVisible(p,false));
        assertTrue(p.isActivo());
    }
}
