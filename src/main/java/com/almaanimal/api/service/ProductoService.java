package com.almaanimal.api.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.almaanimal.api.dto.ProductoRequest;
import com.almaanimal.api.dto.ProductoResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.Categoria;
import com.almaanimal.api.model.Producto;
import com.almaanimal.api.repository.CategoriaRepository;
import com.almaanimal.api.repository.ProductoRepository;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;

    public ProductoService(
            ProductoRepository productoRepository,
            CategoriaRepository categoriaRepository
    ) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    // Catálogo público: solamente productos activos
    @Transactional(readOnly = true)
    public List<ProductoResponse> listar() {
        return productoRepository.findAll()
                .stream()
                .filter(Producto::isActivo)
                .map(ProductoResponse::from)
                .toList();
    }

    // Catálogo administrativo: todos los productos
    @Transactional(readOnly = true)
    public List<ProductoResponse> listarTodos() {
        return productoRepository.findAll()
                .stream()
                .map(ProductoResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtener(String id) {

        Producto producto = buscar(id);

        if (!producto.isActivo()) {
            throw new ResourceNotFoundException(
                    "Producto no disponible"
            );
        }

        return ProductoResponse.from(producto);
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerAdministrativo(String id) {
        return ProductoResponse.from(buscar(id));
    }

    @Transactional
    public ProductoResponse crear(ProductoRequest request) {

        Producto producto = new Producto();

        producto.setId(generarId(request.nombre()));
        producto.setCodigo(generarCodigo());

        aplicar(producto, request);

        return ProductoResponse.from(
                productoRepository.save(producto)
        );
    }

    @Transactional
    public ProductoResponse actualizar(
            String id,
            ProductoRequest request
    ) {

        Producto producto = buscarParaActualizar(id);

        // La lectura se realiza bajo el mismo bloqueo que reserva y repone unidades.
        // No aceptar formularios antiguos, ni clientes que omitan la referencia.
        if (request.stockOriginal() == null || request.stockOriginal() < 0) {
            throw new BusinessException("Vuelve a abrir el formulario para comprobar el stock actual.",
                    HttpStatus.CONFLICT);
        }
        if (!Objects.equals(producto.getStock(), request.stockOriginal())) {
            throw new BusinessException("El stock cambió mientras editabas el producto. " +
                    "Vuelve al listado y abre el formulario nuevamente antes de guardar.",
                    HttpStatus.CONFLICT);
        }

        aplicar(producto, request);

        return ProductoResponse.from(
                productoRepository.save(producto)
        );
    }

    // Eliminación lógica: conserva el historial de compras
    @Transactional
    public void eliminar(String id) {

        Producto producto = buscarParaActualizar(id);

        producto.setActivo(false);
        producto.setDestacado(false);

        productoRepository.save(producto);
    }

    private Producto buscar(String id) {

        return productoRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Producto no encontrado: " + id
                        )
                );
    }

    private Producto buscarParaActualizar(String id) {

        return productoRepository.buscarParaActualizarStock(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Producto no encontrado: " + id
                        )
                );
    }

    private void aplicar(
            Producto producto,
            ProductoRequest r
    ) {

        Categoria categoria =
                categoriaRepository.findByNombreIgnoreCase(
                        r.categoria().trim()
                ).orElseThrow(() ->
                        new BusinessException(
                                "La categoría no existe: " + r.categoria(),
                                HttpStatus.BAD_REQUEST
                        )
                );

        boolean visible = r.activo() == null ? producto.isActivo() : r.activo();
        if (visible && categoriaRepository.bloquearActiva(categoria.getId()).isEmpty()) {
            throw new BusinessException("Selecciona una categoría activa antes de publicar el producto.", HttpStatus.CONFLICT);
        }

        if (r.precioAnterior() != null &&
                r.precioAnterior().compareTo(r.precio()) < 0) {

            throw new BusinessException(
                    "El precio anterior no puede ser menor al precio actual",
                    HttpStatus.BAD_REQUEST
            );
        }

        producto.setNombre(r.nombre().trim());
        producto.setDescripcion(r.descripcion());
        producto.setPrecio(r.precio());
        producto.setPrecioAnterior(r.precioAnterior());
        producto.setDescuento(r.descuento());
        producto.setStock(r.stock());

        if (r.stockCritico() != null) {
            producto.setStockCritico(r.stockCritico());
        }

        producto.setImagen(r.imagen());
        producto.setCategoria(categoria);

        // Información específica de Alma Animal
        producto.setProposito(r.proposito());
        producto.setIngredientes(r.ingredientes());
        producto.setModoUso(r.modoUso());
        producto.setAdvertencia(r.advertencia());
        producto.setContenidoMl(r.contenidoMl());

        if (r.activo() != null) {
            producto.setActivo(r.activo());
        }

        if (r.destacado() != null) {
            producto.setDestacado(r.destacado());
        }

        if (!producto.isActivo()) {
            producto.setDestacado(false);
        }
    }

    private String generarId(String nombre) {

        String base = slug(nombre);

        if (base.length() > 90) {
            base = base.substring(0, 90);
        }

        String candidato = base;
        int n = 2;

        while (productoRepository.existsById(candidato)) {
            candidato = base + "-" + n++;
        }

        return candidato;
    }

    private String generarCodigo() {

        long n = productoRepository.count() + 1;

        String codigo;

        do {
            codigo = String.format(
                    Locale.ROOT, "AA-%03d", n++
            );
        } while (productoRepository.existsByCodigo(codigo));

        return codigo;
    }

    static String slug(String texto) {

        String sinTildes = Normalizer.normalize(
                texto,
                Normalizer.Form.NFD
        ).replaceAll("\\p{M}", "");

        String slug = sinTildes.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");

        return slug.isEmpty() ? "producto" : slug;
    }
}