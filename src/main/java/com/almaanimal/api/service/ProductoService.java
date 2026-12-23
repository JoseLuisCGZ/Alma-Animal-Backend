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
import com.almaanimal.api.model.CatalogoLanzamiento;
import com.almaanimal.api.model.Producto;
import com.almaanimal.api.model.VariantesBorrador;
import com.almaanimal.api.repository.CategoriaRepository;
import com.almaanimal.api.repository.ProductoRepository;

@Service
public class ProductoService {

    @org.springframework.beans.factory.annotation.Value("${app.catalogo.solo-floral:true}")
    private boolean soloFloral = true;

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
                .filter(p -> CatalogoLanzamiento.productoVisible(p, soloFloral))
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

        if (!CatalogoLanzamiento.productoVisible(producto, soloFloral)) {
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

        if (!Objects.equals(producto.getTipoProducto(), request.tipoProducto())) {
            if (producto.isActivo() || !Boolean.FALSE.equals(request.activo())) {
                throw new BusinessException("Desactiva el producto antes de cambiar su tipo y guárdalo desactivado.", HttpStatus.CONFLICT);
            }
            if (productoRepository.referenciaPedidoParaCambioTipo(id).isPresent()) {
                throw new BusinessException("El producto tiene historial de pedidos. Crea otro producto para conservarlo.", HttpStatus.CONFLICT);
            }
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
        if (!r.isFichaValida()) {
            throw new BusinessException("Revisa los campos correspondientes al tipo de producto.", HttpStatus.BAD_REQUEST);
        }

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

        String grupo = categoriaRepository.grupoActualParaProducto(categoria.getId())
                .orElseThrow(() -> new BusinessException("La subcategoría ya no existe.", HttpStatus.CONFLICT));
        boolean grupoCompatible = "FLORAL".equals(r.tipoProducto())
                ? "FLORAL".equals(grupo)
                : "ACCESORIOS".equals(grupo) || "OTROS".equals(grupo);
        if (!grupoCompatible) {
            throw new BusinessException("Selecciona una subcategoría compatible con el tipo de producto.", HttpStatus.CONFLICT);
        }

        if (r.precioAnterior() != null &&
                r.precioAnterior().compareTo(r.precio()) < 0) {

            throw new BusinessException(
                    "El precio anterior no puede ser menor al precio actual",
                    HttpStatus.BAD_REQUEST
            );
        }

        var variantes = validarBorradorVariantes(producto, r, visible);

        var esquema = com.almaanimal.api.model.Caracteristicas.definiciones(
                categoriaRepository.caracteristicasActualesParaProducto(categoria.getId()).orElse("[]"));
        boolean mismaCategoria = producto.getCategoria() != null && Objects.equals(producto.getCategoria().getId(), categoria.getId());
        var anteriores = producto.getCaracteristicas();
        if (r.caracteristicas() == null && !mismaCategoria && !anteriores.isEmpty()) {
            throw new BusinessException("Vuelve a abrir el formulario antes de cambiar la subcategoría con características.", HttpStatus.CONFLICT);
        }
        var atributos = com.almaanimal.api.model.Caracteristicas.validarValores(esquema,
                r.caracteristicas() != null ? r.caracteristicas() : mismaCategoria ? anteriores : List.of());
        producto.setCaracteristicas(atributos);

        producto.setNombre(r.nombre().trim());
        producto.setDescripcion(r.descripcion());
        producto.setPrecio(r.precio());
        producto.setPrecioAnterior(r.precioAnterior());
        producto.setDescuento(r.descuento());
        producto.setVariantesBorrador(variantes);
        producto.setStock(VariantesBorrador.configurado(variantes) ? VariantesBorrador.stockDisponible(variantes) : r.stock());

        if (r.stockCritico() != null) {
            producto.setStockCritico(r.stockCritico());
        }

        producto.setImagen(r.imagen());
        producto.setCategoria(categoria);

        boolean floral = "FLORAL".equals(r.tipoProducto());
        producto.setTipoProducto(r.tipoProducto());
        producto.setProposito(floral ? opcional(r.proposito()) : null);
        producto.setIngredientes(floral ? opcional(r.ingredientes()) : null);
        producto.setModoUso(floral ? opcional(r.modoUso()) : null);
        producto.setAdvertencia(opcional(r.advertencia()));
        producto.setContenidoMl(floral ? r.contenidoMl() : null);
        producto.setMaterial(floral ? null : opcional(r.material()));
        producto.setTamanio(floral ? null : opcional(r.tamanio()));
        producto.setColor(floral ? null : opcional(r.color()));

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

    private VariantesBorrador.Config validarBorradorVariantes(Producto producto, ProductoRequest r, boolean visible) {
        var anterior = producto.getVariantesBorrador();
        var nueva = r.variantesBorrador() == null ? anterior : VariantesBorrador.validar(r.variantesBorrador());
        if (!VariantesBorrador.configurado(nueva)) return nueva;
        if (!"ACCESORIO".equals(r.tipoProducto())) {
            throw new BusinessException("Los preparados florales no admiten variantes en este bloque.", HttpStatus.BAD_REQUEST);
        }
        if (visible || (producto.getCategoria() != null && producto.isActivo())) {
            throw new BusinessException("Desactiva el producto antes de configurar variantes. Las ventas con variantes aún no están habilitadas.", HttpStatus.CONFLICT);
        }
        if (!VariantesBorrador.configurado(anterior) && producto.getCategoria() != null
                && productoRepository.referenciaPedidoParaCambioTipo(producto.getId()).isPresent()) {
            throw new BusinessException("El producto tiene historial de pedidos. Crea un producto nuevo para configurar variantes.", HttpStatus.CONFLICT);
        }
        if (r.stock() == null || r.stock() != VariantesBorrador.stockDisponible(nueva)) {
            throw new BusinessException("El stock debe coincidir con la suma de las combinaciones habilitadas.", HttpStatus.BAD_REQUEST);
        }
        return nueva;
    }

    private static String opcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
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