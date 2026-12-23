package com.almaanimal.api.service;

import com.almaanimal.api.dto.ProductoRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Categoria;
import com.almaanimal.api.model.Producto;
import com.almaanimal.api.repository.CategoriaRepository;
import com.almaanimal.api.repository.ProductoRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CambioTipoProductoTest {
    private final ProductoRepository repo = mock(ProductoRepository.class);
    private final CategoriaRepository categorias = mock(CategoriaRepository.class);
    private final ProductoService servicio = new ProductoService(repo, categorias);

    private Producto existente(boolean activo) {
        Producto p = new Producto(); p.setId("qa"); p.setCodigo("AA-QA"); p.setStock(4);
        p.setNombre("QA"); p.setPrecio(BigDecimal.TEN); p.setActivo(activo);
        p.setContenidoMl(100); p.setIngredientes("Texto anterior");
        when(repo.buscarParaActualizarStock("qa")).thenReturn(Optional.of(p));
        return p;
    }
    private ProductoRequest accesorio(boolean activo) {
        return new ProductoRequest("QA", "Descripción", BigDecimal.TEN, null, null,
                4, 1, "Camas y descanso", null, null, null, null, null, null,
                activo, false, 4, "ACCESORIO", "Algodón", null, null);
    }
    private void categoria(String grupo) {
        Categoria c = new Categoria(); c.setId(1L); c.setNombre("Camas y descanso");
        c.setGrupo(grupo);
        when(categorias.findByNombreIgnoreCase("Camas y descanso")).thenReturn(Optional.of(c));
        when(categorias.grupoActualParaProducto(1L)).thenReturn(Optional.of(grupo));
        when(categorias.bloquearActiva(1L)).thenReturn(Optional.of(1L));
    }
    @Test void corrigeProductoInactivoSinPedidos() {
        Producto p = existente(false); categoria("ACCESORIOS");
        when(repo.referenciaPedidoParaCambioTipo("qa")).thenReturn(Optional.empty());
        when(repo.save(p)).thenReturn(p);
        var r = servicio.actualizar("qa", accesorio(false));
        assertEquals("ACCESORIO", r.tipoProducto()); assertNull(r.contenidoMl());
        assertNull(r.ingredientes()); assertEquals(4, r.stock()); assertFalse(r.activo());
        assertEquals("qa", r.id()); assertEquals("AA-QA", r.codigo());
    }
    @Test void noCambiaProductoConHistorial() {
        Producto p = existente(false);
        when(repo.referenciaPedidoParaCambioTipo("qa")).thenReturn(Optional.of(1L));
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> servicio.actualizar("qa", accesorio(false))).getStatus());
        assertEquals("FLORAL", p.getTipoProducto()); verify(repo, never()).save(any());
    }
    @Test void noCambiaProductoActivo() {
        existente(true);
        assertThrows(BusinessException.class, () -> servicio.actualizar("qa", accesorio(false)));
        verify(repo, never()).referenciaPedidoParaCambioTipo(anyString());
    }
    @Test void noCambiaYReactivaEnUnaOperacion() {
        existente(false);
        assertThrows(BusinessException.class, () -> servicio.actualizar("qa", accesorio(true)));
        verify(repo, never()).save(any());
    }
    @Test void noCreaAccesorioEnFamiliaFloral() {
        categoria("FLORAL");
        assertEquals(HttpStatus.CONFLICT, assertThrows(BusinessException.class,
                () -> servicio.crear(accesorio(true))).getStatus());
        verify(repo, never()).save(any());
    }
}
