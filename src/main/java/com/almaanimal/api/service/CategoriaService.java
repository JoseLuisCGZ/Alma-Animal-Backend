package com.almaanimal.api.service;

import com.almaanimal.api.dto.CategoriaRequest;
import com.almaanimal.api.dto.CategoriaResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.Categoria;
import com.almaanimal.api.model.CatalogoLanzamiento;
import com.almaanimal.api.repository.CategoriaRepository;
import com.almaanimal.api.repository.ProductoRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoriaService {

    @org.springframework.beans.factory.annotation.Value("${app.catalogo.solo-floral:true}")
    private boolean soloFloral = true;

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productos;

    public CategoriaService(CategoriaRepository categoriaRepository, ProductoRepository productos) {
        this.categoriaRepository = categoriaRepository;
        this.productos = productos;
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar() {
        return categoriaRepository.findByActivoTrueOrderByOrdenAscNombreAscIdAsc()
                .stream().filter(c -> CatalogoLanzamiento.categoriaVisible(c, soloFloral)).map(CategoriaResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listarGestion() {
        return categoriaRepository.findAllByOrderByOrdenAscNombreAscIdAsc()
                .stream().map(CategoriaResponse::from).toList();
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest r) {
        Categoria c = new Categoria();
        aplicar(c, r);
        return CategoriaResponse.from(categoriaRepository.saveAndFlush(c));
    }

    // La comprobacion se realiza despues de bloquear la categoria y sin una
    // instantanea antigua. Las altas/reactivaciones de productos toman el mismo bloqueo.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CategoriaResponse actualizar(Long id, CategoriaRequest r) {
        Categoria c = categoriaRepository.buscarParaEditar(id).orElseThrow(() ->
                new ResourceNotFoundException("Categoría no encontrada"));
        if (Boolean.FALSE.equals(r.activo()) && productos.existsByCategoriaIdAndActivoTrue(id)) {
            throw new BusinessException("Desactiva o traslada primero los productos activos de esta categoría.", HttpStatus.CONFLICT);
        }
        aplicar(c, r);
        return CategoriaResponse.from(categoriaRepository.saveAndFlush(c));
    }

    private void aplicar(Categoria c, CategoriaRequest r) {
        if (r.nombre() == null || r.nombre().isBlank() || r.nombre().strip().length() > 50
                || r.activo() == null || r.orden() == null || r.orden() < 0 || r.orden() > 9999) {
            throw new BusinessException("Datos de categoría inválidos", HttpStatus.BAD_REQUEST);
        }
        String nombre = r.nombre().strip();
        if (categoriaRepository.findByNombreIgnoreCase(nombre)
                .filter(otra -> !java.util.Objects.equals(otra.getId(), c.getId())).isPresent()) {
            throw new BusinessException("Ya existe una categoría con ese nombre", HttpStatus.CONFLICT);
        }
        // Las llamadas antiguas sin grupo conservan los metadatos existentes.
        if (r.grupo() != null) {
            if (!java.util.Set.of("FLORAL", "ACCESORIOS", "OTROS").contains(r.grupo())
                    || (r.color() != null && !r.color().matches("#[0-9a-fA-F]{6}"))
                    || (r.descripcion() != null && r.descripcion().strip().length() > 250)) {
                throw new BusinessException("Grupo, color o descripción inválidos", HttpStatus.BAD_REQUEST);
            }
            if (c.getId() != null && !r.grupo().equals(c.getGrupo())
                    && productos.existsByCategoriaId(c.getId())) {
                throw new BusinessException("Traslada primero los productos de esta subcategoría antes de cambiar su grupo.", HttpStatus.CONFLICT);
            }
            c.setGrupo(r.grupo());
            c.setColor(r.color() == null ? null : r.color().toUpperCase(java.util.Locale.ROOT));
            c.setDescripcion(r.descripcion() == null || r.descripcion().isBlank() ? null : r.descripcion().strip());
        }
        if (r.caracteristicas() != null) {
            var definiciones = com.almaanimal.api.model.Caracteristicas.validarDefiniciones(r.caracteristicas());
            if (c.getId() != null && !com.almaanimal.api.model.Caracteristicas.cambioCompatible(c.getCaracteristicas(), definiciones)
                    && productos.existsByCategoriaId(c.getId())) {
                throw new BusinessException("Esta subcategoría tiene productos. Puedes añadir campos opcionales, pero no eliminar ni modificar las definiciones existentes.", HttpStatus.CONFLICT);
            }
            c.setCaracteristicas(definiciones);
        }
        c.setNombre(nombre);
        c.setActivo(r.activo());
        c.setOrden(r.orden());
    }
}
