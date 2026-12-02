package com.almaanimal.api.controller;

import com.almaanimal.api.dto.DescuentoRequest;
import com.almaanimal.api.dto.DescuentoResponse;
import com.almaanimal.api.service.DescuentoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/descuentos")
@Tag(name = "Descuentos", description = "Administración de cupones (solo administrador)")
public class DescuentoController {
    private final DescuentoService service;
    public DescuentoController(DescuentoService service) { this.service = service; }

    @GetMapping
    public List<DescuentoResponse> listar() { return service.listar(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public DescuentoResponse crear(@Valid @RequestBody DescuentoRequest r) {
        return service.crear(r);
    }
    @PutMapping("/{id}")
    public DescuentoResponse actualizar(@PathVariable Long id, @Valid @RequestBody DescuentoRequest r) {
        return service.actualizar(id, r);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactivar(@PathVariable Long id) { service.desactivar(id); }
}
