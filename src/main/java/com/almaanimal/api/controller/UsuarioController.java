package com.almaanimal.api.controller;

import com.almaanimal.api.dto.BloqueoUsuarioRequest;
import com.almaanimal.api.dto.UsuarioRequest;
import com.almaanimal.api.dto.UsuarioResumen;
import com.almaanimal.api.service.UsuarioService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuarios", description = "Administración de cuentas con datos mínimos")
public class UsuarioController {
    private final UsuarioService usuarioService;
    public UsuarioController(UsuarioService usuarioService) { this.usuarioService = usuarioService; }
    @GetMapping public List<UsuarioResumen> listar() { return usuarioService.listar(); }
    @GetMapping("/{id}") public UsuarioResumen obtener(@PathVariable Long id) { return usuarioService.obtener(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResumen crear(@Valid @RequestBody UsuarioRequest r) { return usuarioService.crearInterno(r); }
    @PutMapping("/{id}")
    public UsuarioResumen actualizar(@PathVariable Long id, @Valid @RequestBody UsuarioRequest r) {
        return usuarioService.actualizar(id, r);
    }
    @PatchMapping("/{id}/bloqueo")
    public UsuarioResumen bloqueo(@PathVariable Long id, @Valid @RequestBody BloqueoUsuarioRequest r) {
        return usuarioService.cambiarBloqueo(id, r.bloqueado());
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) { usuarioService.eliminar(id); }
}
