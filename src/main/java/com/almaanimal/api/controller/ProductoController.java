package com.almaanimal.api.controller;

import com.almaanimal.api.dto.ProductoRequest;
import com.almaanimal.api.dto.ProductoResponse;
import com.almaanimal.api.service.ProductoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/productos")
@Tag(
        name = "Productos",
        description = "Catálogo y administración de productos de Alma Animal"
)
public class ProductoController {

    private final ProductoService productoService;

    public ProductoController(
            ProductoService productoService
    ) {
        this.productoService = productoService;
    }

    @Operation(summary = "Listar productos")
    @GetMapping
    public List<ProductoResponse> listar(
            Authentication authentication
    ) {

        if (esAdministrador(authentication)) {
            return productoService.listarTodos();
        }

        return productoService.listar();
    }

    @Operation(summary = "Consultar detalle de un producto")
    @GetMapping("/{id}")
    public ProductoResponse obtener(
            @PathVariable String id,
            Authentication authentication
    ) {

        if (esAdministrador(authentication)) {
            return productoService.obtenerAdministrativo(id);
        }

        return productoService.obtener(id);
    }

    @Operation(summary = "Crear producto (Administrador)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductoResponse crear(
            @Valid @RequestBody ProductoRequest request
    ) {

        return productoService.crear(request);
    }

    @Operation(summary = "Actualizar producto (Administrador)")
    @PutMapping("/{id}")
    public ProductoResponse actualizar(
            @PathVariable String id,
            @Valid @RequestBody ProductoRequest request
    ) {

        return productoService.actualizar(id, request);
    }

    @Operation(summary = "Desactivar producto (Administrador)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id) {

        productoService.eliminar(id);
    }

    private boolean esAdministrador(
            Authentication authentication
    ) {

        return authentication != null &&
                authentication.isAuthenticated() &&
                authentication.getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                                authority.getAuthority()
                                        .equals("ROLE_ADMINISTRADOR")
                        );
    }
}