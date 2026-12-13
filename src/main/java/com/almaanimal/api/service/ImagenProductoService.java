package com.almaanimal.api.service;

import com.almaanimal.api.dto.ProductoRequest;
import com.almaanimal.api.dto.ProductoResponse;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.Producto;
import com.almaanimal.api.repository.ProductoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

@Service
public class ImagenProductoService {
    static final int MAX_FOTOS = 5;
    static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final String PREFIJO = "/api/v1/productos/imagenes/";
    private final JdbcTemplate db;
    private final ProductoRepository productos;
    private final ProductoService servicio;

    public ImagenProductoService(JdbcTemplate db, ProductoRepository productos, ProductoService servicio) {
        this.db = db;
        this.productos = productos;
        this.servicio = servicio;
    }

    public record Foto(String id, String ruta) {}
    private record Seleccion(Foto foto, byte[] bytes, boolean nueva) {}

    @Transactional(readOnly = true)
    public List<Foto> listar(String id, boolean admin) {
        ProductoResponse producto = admin ? servicio.obtenerAdministrativo(id) : servicio.obtener(id);
        return actuales(id, producto.imagen());
    }

    private List<Foto> actuales(String id, String portada) {
        List<Foto> fotos = db.query("SELECT id, ruta FROM producto_imagenes WHERE producto_id=? ORDER BY posicion",
                (rs, n) -> new Foto(rs.getString("id"), rs.getString("ruta")), id);
        if (fotos.isEmpty() && portada != null && !portada.isBlank()) {
            return List.of(new Foto("anterior", portada));
        }
        return fotos;
    }

    @Transactional(readOnly = true)
    public byte[] obtenerFoto(String id) {
        if (!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new ResourceNotFoundException("Fotografía no encontrada");
        }
        return db.query("SELECT contenido FROM producto_imagenes WHERE id=? AND contenido IS NOT NULL",
                (rs, n) -> rs.getBytes(1), id).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Fotografía no encontrada"));
    }

    @Transactional
    public ProductoResponse crear(ProductoRequest request, List<String> orden, List<MultipartFile> archivos) {
        List<Seleccion> seleccion = preparar(List.of(), orden, archivos);
        ProductoResponse creado = servicio.crear(request);
        Producto producto = productos.findById(creado.id()).orElseThrow();
        return aplicar(producto, List.of(), seleccion);
    }

    @Transactional
    public ProductoResponse actualizar(String id, ProductoRequest request, List<String> orden, List<MultipartFile> archivos) {
        // El mismo bloqueo que utiliza el CRUD y las operaciones de inventario.
        Producto producto = productos.buscarParaActualizarStock(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado"));
        List<Foto> anteriores = actuales(id, producto.getImagen());
        List<Seleccion> seleccion = preparar(anteriores, orden, archivos);
        servicio.actualizar(id, request);
        return aplicar(producto, anteriores, seleccion);
    }

    private List<Seleccion> preparar(List<Foto> anteriores, List<String> orden, List<MultipartFile> archivos) {
        List<MultipartFile> ficheros = archivos == null ? List.of() : archivos;
        if (orden == null || orden.size() > MAX_FOTOS || ficheros.size() > MAX_FOTOS)
            throw invalida("Se permiten hasta cinco fotografías por producto.");
        Map<String, Foto> existentes = new HashMap<>();
        anteriores.forEach(f -> existentes.put(f.id(), f));
        Set<String> usados = new HashSet<>();
        Set<Integer> nuevos = new HashSet<>();
        List<Seleccion> resultado = new ArrayList<>();
        for (String clave : orden) {
            if (clave == null || !usados.add(clave)) throw invalida("Orden de fotografías inválido.");
            if (clave.matches("nuevo:[0-4]")) {
                int indice = Integer.parseInt(clave.substring(6));
                if (indice >= ficheros.size() || !nuevos.add(indice)) throw invalida("Archivo no encontrado en el formulario.");
                String id = UUID.randomUUID().toString();
                resultado.add(new Seleccion(new Foto(id, PREFIJO + id), convertir(ficheros.get(indice)), true));
            } else {
                Foto previa = existentes.get(clave);
                if (previa == null) throw invalida("Una fotografía ya no pertenece al producto. Recarga el formulario.");
                if ("anterior".equals(clave)) {
                    resultado.add(new Seleccion(new Foto(UUID.randomUUID().toString(), previa.ruta()), null, true));
                } else {
                    resultado.add(new Seleccion(previa, null, false));
                }
            }
        }
        if (nuevos.size() != ficheros.size()) throw invalida("Hay archivos que no pertenecen al orden indicado.");
        return resultado;
    }

    private ProductoResponse aplicar(Producto producto, List<Foto> anteriores, List<Seleccion> seleccion) {
        String id = producto.getId();
        // Primero se materializa el producto: la tabla de fotos tiene una clave foránea.
        producto.setImagen(seleccion.isEmpty() ? null : seleccion.get(0).foto().ruta());
        productos.saveAndFlush(producto);
        Set<String> conservar = new HashSet<>();
        seleccion.forEach(f -> conservar.add(f.foto().id()));
        for (Foto foto : anteriores) {
            if (!"anterior".equals(foto.id()) && !conservar.contains(foto.id())) {
                db.update("DELETE FROM producto_imagenes WHERE producto_id=? AND id=?", id, foto.id());
            }
        }
        // Desplaza temporalmente posiciones para poder intercambiar portada sin conflictos.
        db.update("UPDATE producto_imagenes SET posicion=posicion+10 WHERE producto_id=?", id);
        for (int i = 0; i < seleccion.size(); i++) {
            Seleccion s = seleccion.get(i);
            if (s.nueva()) {
                db.update("INSERT INTO producto_imagenes (id, producto_id, posicion, ruta, contenido) VALUES (?, ?, ?, ?, ?)",
                        s.foto().id(), id, i, s.foto().ruta(), s.bytes());
            } else {
                db.update("UPDATE producto_imagenes SET posicion=? WHERE producto_id=? AND id=?", i, id, s.foto().id());
            }
        }
        return ProductoResponse.from(producto);
    }

    // No confiamos en el nombre del archivo ni en el MIME enviado por el cliente.
    // Decodificamos, limitamos dimensiones y volvemos a generar un JPEG sin metadatos originales.
    static byte[] convertir(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty() || archivo.getSize() > MAX_BYTES)
            throw invalida("La fotografía debe pesar como máximo 2 MB después de optimizarla.");
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(archivo.getBytes()))) {
            if (entrada == null) throw invalida("Imagen inválida.");
            Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) throw invalida("Formato de imagen no admitido.");
            ImageReader lector = lectores.next();
            try {
                String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("jpeg", "jpg", "png").contains(formato)) throw invalida("Utiliza una fotografía JPEG o PNG.");
                lector.setInput(entrada, true, true);
                int ancho = lector.getWidth(0), alto = lector.getHeight(0);
                if (ancho < 1 || alto < 1 || ancho > 2000 || alto > 2000)
                    throw invalida("La imagen supera las dimensiones permitidas.");
                BufferedImage original = lector.read(0);
                BufferedImage rgb = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = rgb.createGraphics();
                try { g.setColor(Color.WHITE); g.fillRect(0, 0, ancho, alto); g.drawImage(original, 0, 0, null); }
                finally { g.dispose(); }
                ByteArrayOutputStream salida = new ByteArrayOutputStream();
                if (!ImageIO.write(rgb, "jpeg", salida) || salida.size() > MAX_BYTES)
                    throw invalida("No se pudo optimizar la fotografía. Utiliza una imagen más pequeña.");
                return salida.toByteArray();
            } finally { lector.dispose(); }
        } catch (IOException ex) { throw invalida("No se pudo leer la fotografía."); }
    }

    private static BusinessException invalida(String mensaje) {
        return new BusinessException(mensaje, HttpStatus.BAD_REQUEST);
    }
}
