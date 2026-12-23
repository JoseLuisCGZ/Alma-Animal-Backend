package com.almaanimal.api.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import com.almaanimal.api.dto.ProductoRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Categoria;
import com.almaanimal.api.model.Producto;
import com.almaanimal.api.repository.CategoriaRepository;
import com.almaanimal.api.repository.ProductoRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class ProductoServiceTest {

    private static ProductoRequest solicitud(Integer original, int nuevo) {
        return new ProductoRequest("Demo", "Descripción", new BigDecimal("12990"),
                null, null, nuevo, 3, "Terapia floral", null, null, null, null,
                "Advertencia de prueba", 30, true, false, original);
    }

    private static Producto existente(int stock) {
        Producto p = new Producto();
        p.setId("demo"); p.setCodigo("AA-001"); p.setNombre("Original");
        p.setPrecio(new BigDecimal("10000")); p.setStock(stock);
        return p;
    }

    @Test void rechazaFormularioAbiertoAntesDeUnaReserva() {
        ProductoRepository repo = mock(ProductoRepository.class);
        CategoriaRepository categorias = mock(CategoriaRepository.class);
        Producto p = existente(17);
        when(repo.buscarParaActualizarStock("demo")).thenReturn(Optional.of(p));
        ProductoService servicio = new ProductoService(repo, categorias);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> servicio.actualizar("demo", solicitud(20, 20)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals(17, p.getStock());
        assertEquals("Original", p.getNombre());
        verify(repo, never()).save(any());
        verifyNoInteractions(categorias);
    }

    @Test void rechazaActualizacionSinStockOriginal() {
        ProductoRepository repo = mock(ProductoRepository.class);
        CategoriaRepository categorias = mock(CategoriaRepository.class);
        Producto p = existente(17);
        when(repo.buscarParaActualizarStock("demo")).thenReturn(Optional.of(p));
        ProductoService servicio = new ProductoService(repo, categorias);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> servicio.actualizar("demo", solicitud(null, 30)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals(17, p.getStock());
        verify(repo, never()).save(any());
        verifyNoInteractions(categorias);
    }

    @Test void permiteAjusteManualConStockVigente() {
        ProductoRepository repo = mock(ProductoRepository.class);
        CategoriaRepository categorias = mock(CategoriaRepository.class);
        Producto p = existente(17);
        Categoria c = new Categoria(); c.setNombre("Terapia floral");
        when(repo.buscarParaActualizarStock("demo")).thenReturn(Optional.of(p));
        when(categorias.findByNombreIgnoreCase("Terapia floral")).thenReturn(Optional.of(c));
        c.setId(1L);
        when(categorias.bloquearActiva(1L)).thenReturn(Optional.of(1L));
        when(categorias.grupoActualParaProducto(1L)).thenReturn(Optional.of("FLORAL"));
        when(repo.save(p)).thenReturn(p);
        ProductoService servicio = new ProductoService(repo, categorias);
        assertEquals(25, servicio.actualizar("demo", solicitud(17, 25)).stock());
        assertEquals(25, p.getStock());
        verify(repo).save(p);
    }

    @Test void permiteEditarProductoAgotadoConReferenciaCero() {
        ProductoRepository repo = mock(ProductoRepository.class);
        CategoriaRepository categorias = mock(CategoriaRepository.class);
        Producto p = existente(0);
        Categoria c = new Categoria(); c.setNombre("Terapia floral");
        when(repo.buscarParaActualizarStock("demo")).thenReturn(Optional.of(p));
        when(categorias.findByNombreIgnoreCase("Terapia floral")).thenReturn(Optional.of(c));
        c.setId(1L);
        when(categorias.bloquearActiva(1L)).thenReturn(Optional.of(1L));
        when(categorias.grupoActualParaProducto(1L)).thenReturn(Optional.of("FLORAL"));
        when(repo.save(p)).thenReturn(p);
        ProductoService servicio = new ProductoService(repo, categorias);
        assertEquals(0, servicio.actualizar("demo", solicitud(0, 0)).stock());
        verify(repo).save(p);
    }


    @Test void noPublicaProductoEnCategoriaInactiva() {
        ProductoRepository repo = mock(ProductoRepository.class);
        CategoriaRepository categorias = mock(CategoriaRepository.class);
        Producto p = existente(17);
        Categoria c = new Categoria(); c.setId(1L); c.setActivo(false);
        when(repo.buscarParaActualizarStock("demo")).thenReturn(Optional.of(p));
        when(categorias.findByNombreIgnoreCase("Terapia floral")).thenReturn(Optional.of(c));
        when(categorias.bloquearActiva(1L)).thenReturn(Optional.empty());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> new ProductoService(repo, categorias).actualizar("demo", solicitud(17, 25)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals(17, p.getStock());
        verify(repo, never()).save(any());
    }

    private ProductoRequest accesorio(Integer original) {
        return new ProductoRequest("Collar demo", "Collar de prueba", new BigDecimal("5990"),
                null, null, 2, 1, "Accesorios", null, null, null, null,
                null, null, true, false, original, "ACCESORIO", "Nylon", "M", "Azul");
    }

    @Test void guardaAccesorioSinMililitros() {
        ProductoRepository repo = mock(ProductoRepository.class);
        CategoriaRepository categorias = mock(CategoriaRepository.class);
        Categoria c = new Categoria(); c.setId(1L); c.setNombre("Accesorios");
        when(categorias.findByNombreIgnoreCase("Accesorios")).thenReturn(Optional.of(c));
        when(categorias.bloquearActiva(1L)).thenReturn(Optional.of(1L));
        when(categorias.grupoActualParaProducto(1L)).thenReturn(Optional.of("ACCESORIOS"));
        when(repo.save(any(Producto.class))).thenAnswer(i -> i.getArgument(0));
        var respuesta = new ProductoService(repo, categorias).crear(accesorio(null));
        assertEquals("ACCESORIO", respuesta.tipoProducto());
        assertEquals(null, respuesta.contenidoMl());
        assertEquals("Nylon", respuesta.material());
        assertEquals("M", respuesta.tamanio());
        assertEquals("Azul", respuesta.color());
    }

    @Test void rechazaCambiarTipoDeProductoExistente() {
        ProductoRepository repo = mock(ProductoRepository.class);
        CategoriaRepository categorias = mock(CategoriaRepository.class);
        Producto p = existente(17);
        when(repo.buscarParaActualizarStock("demo")).thenReturn(Optional.of(p));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> new ProductoService(repo, categorias).actualizar("demo", accesorio(17)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("FLORAL", p.getTipoProducto());
        verifyNoInteractions(categorias);
        verify(repo, never()).save(any());
    }

    @Test
    void slugQuitaTildesEspaciosYSimbolos() {
        assertEquals("bomba-periferica-apm37", ProductoService.slug("Bomba periférica APm37"));
    }

    @Test
    void slugDeTextoVacioUsaValorPorDefecto() {
        assertEquals("producto", ProductoService.slug("***"));
    }
}
