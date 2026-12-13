package com.almaanimal.api.controller;

import com.almaanimal.api.dto.ProductoRequest;
import com.almaanimal.api.dto.ProductoResponse;
import com.almaanimal.api.service.ImagenProductoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController
@RequestMapping("/api/v1/productos")
@Tag(name = "Fotografías de productos")
public class ImagenProductoController {
    private final ImagenProductoService servicio;
    public ImagenProductoController(ImagenProductoService servicio) { this.servicio = servicio; }

    @GetMapping("/{id}/imagenes")
    @Operation(summary = "Consultar galería del producto")
    public List<ImagenProductoService.Foto> listar(@PathVariable String id, Authentication auth) {
        boolean admin = auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
        return servicio.listar(id, admin);
    }

    @GetMapping(value = "/imagenes/{fotoId}", produces = MediaType.IMAGE_JPEG_VALUE)
    @Operation(summary = "Obtener fotografía")
    public ResponseEntity<byte[]> foto(@PathVariable String fotoId) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noStore()).body(servicio.obtenerFoto(fotoId));
    }

    // SecurityConfig ya limita las escrituras bajo /api/v1/productos/** al Administrador.
    @PostMapping(value = "/con-imagenes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear producto con fotografías (Administrador)")
    public ProductoResponse crear(@Valid @RequestPart("producto") ProductoRequest producto,
            @RequestPart("orden") List<String> orden,
            @RequestPart(value = "archivos", required = false) List<MultipartFile> archivos) {
        return servicio.crear(producto, orden, archivos);
    }

    @PutMapping(value = "/{id}/con-imagenes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Actualizar producto y galería (Administrador)")
    public ProductoResponse actualizar(@PathVariable String id,
            @Valid @RequestPart("producto") ProductoRequest producto,
            @RequestPart("orden") List<String> orden,
            @RequestPart(value = "archivos", required = false) List<MultipartFile> archivos) {
        return servicio.actualizar(id, producto, orden, archivos);
    }
}
