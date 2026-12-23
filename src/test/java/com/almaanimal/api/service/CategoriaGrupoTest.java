package com.almaanimal.api.service;

import com.almaanimal.api.dto.CategoriaRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Categoria;
import com.almaanimal.api.repository.CategoriaRepository;
import com.almaanimal.api.repository.ProductoRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CategoriaGrupoTest {
    private final CategoriaRepository repo = mock(CategoriaRepository.class);
    private final ProductoRepository productos = mock(ProductoRepository.class);
    private final CategoriaService servicio = new CategoriaService(repo, productos);
    private Categoria existente() {
        Categoria c = new Categoria(); c.setId(2L); c.setNombre("Familia");
        c.setGrupo("FLORAL"); c.setColor("#B5A0CE");
        when(repo.buscarParaEditar(2L)).thenReturn(Optional.of(c));
        when(repo.saveAndFlush(any(Categoria.class))).thenAnswer(i -> i.getArgument(0));
        return c;
    }
    @Test void creaConMetadatos() {
        when(repo.saveAndFlush(any(Categoria.class))).thenAnswer(i -> i.getArgument(0));
        var r = servicio.crear(new CategoriaRequest("Familia nueva",true,20,"FLORAL","#9eb49a","  Descripción  "));
        assertEquals("FLORAL",r.grupo()); assertEquals("#9EB49A",r.color()); assertEquals("Descripción",r.descripcion());
    }
    @Test void rechazaGrupoInvalido() {
        assertThrows(BusinessException.class, () -> servicio.crear(new CategoriaRequest("X",true,0,"OTRO",null,null)));
        verify(repo,never()).saveAndFlush(any());
    }
    @Test void rechazaColorInvalido() {
        assertThrows(BusinessException.class, () -> servicio.crear(new CategoriaRequest("X",true,0,"FLORAL","red",null)));
        verify(repo,never()).saveAndFlush(any());
    }
    @Test void noMueveCategoriaConProductos() {
        Categoria c=existente(); when(productos.existsByCategoriaId(2L)).thenReturn(true);
        var e=assertThrows(BusinessException.class,()->servicio.actualizar(2L,new CategoriaRequest("Familia",true,0,"ACCESORIOS",null,null)));
        assertEquals(HttpStatus.CONFLICT,e.getStatus()); assertEquals("FLORAL",c.getGrupo());
        verify(repo,never()).saveAndFlush(any());
    }
    @Test void peticionAntiguaConservaMetadatos() {
        existente(); var r=servicio.actualizar(2L,new CategoriaRequest("Familia",true,3));
        assertEquals("FLORAL",r.grupo()); assertEquals("#B5A0CE",r.color());
    }
    @Test void permiteQuitarColor() {
        existente(); var r=servicio.actualizar(2L,new CategoriaRequest("Familia",true,3,"FLORAL",null,null));
        assertNull(r.color());
    }
}
