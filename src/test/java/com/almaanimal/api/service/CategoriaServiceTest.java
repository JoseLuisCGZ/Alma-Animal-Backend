package com.almaanimal.api.service;

import com.almaanimal.api.dto.CategoriaRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Categoria;
import com.almaanimal.api.repository.CategoriaRepository;
import com.almaanimal.api.repository.ProductoRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CategoriaServiceTest {
    private final CategoriaRepository repo = mock(CategoriaRepository.class);
    private final ProductoRepository productos = mock(ProductoRepository.class);
    private final CategoriaService servicio = new CategoriaService(repo, productos);

    private Categoria categoria() {
        Categoria c = new Categoria(); c.setId(2L); c.setNombre("Accesorios");
        return c;
    }
    @Test void listaPublicaConsultaSoloActivasOrdenadas() {
        Categoria floral = new Categoria(); floral.setNombre("Familia floral"); floral.setGrupo("FLORAL");
        when(repo.findByActivoTrueOrderByOrdenAscNombreAscIdAsc()).thenReturn(List.of(categoria(), floral));
        assertEquals(List.of("Familia floral"), servicio.listar().stream().map(c -> c.nombre()).toList());
        verify(repo).findByActivoTrueOrderByOrdenAscNombreAscIdAsc();
        verify(repo, never()).findAllByOrderByOrdenAscNombreAscIdAsc();
    }
    @Test void creaCategoriaConOrden() {
        when(repo.saveAndFlush(any(Categoria.class))).thenAnswer(i -> i.getArgument(0));
        var respuesta = servicio.crear(new CategoriaRequest("  Juguetes  ", true, 5));
        assertEquals("Juguetes", respuesta.nombre()); assertEquals(5, respuesta.orden());
        assertTrue(respuesta.activo());
    }
    @Test void rechazaNombreDuplicado() {
        when(repo.findByNombreIgnoreCase("accesorios")).thenReturn(Optional.of(categoria()));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> servicio.crear(new CategoriaRequest("accesorios", true, 0))).getStatus());
        verify(repo, never()).saveAndFlush(any());
    }
    @Test void noDesactivaConProductosActivos() {
        Categoria c = categoria();
        when(repo.buscarParaEditar(2L)).thenReturn(Optional.of(c));
        when(productos.existsByCategoriaIdAndActivoTrue(2L)).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> servicio.actualizar(2L, new CategoriaRequest("Accesorios", false, 0))).getStatus());
        assertTrue(c.isActivo()); verify(repo, never()).saveAndFlush(any());
    }
    @Test void desactivaSinBorrarNiMoverProductos() {
        Categoria c = categoria();
        when(repo.buscarParaEditar(2L)).thenReturn(Optional.of(c));
        when(repo.findByNombreIgnoreCase("Accesorios")).thenReturn(Optional.of(c));
        when(repo.saveAndFlush(c)).thenReturn(c);
        assertFalse(servicio.actualizar(2L, new CategoriaRequest("Accesorios", false, 2)).activo());
        verify(repo).saveAndFlush(c); verify(repo, never()).delete(any(Categoria.class));
    }
}
