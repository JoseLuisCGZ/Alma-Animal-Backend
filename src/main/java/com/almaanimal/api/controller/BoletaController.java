package com.almaanimal.api.controller;

import com.almaanimal.api.dto.BoletaRequest;
import com.almaanimal.api.dto.BoletaResponse;
import com.almaanimal.api.dto.EstadoRequest;
import com.almaanimal.api.dto.SeguimientoRequest;
import com.almaanimal.api.service.BoletaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/boletas")
@Tag(name = "Pedidos", description = "Gestión de pedidos de Alma Animal")
public class BoletaController {
    private final BoletaService boletaService;

    public BoletaController(BoletaService boletaService) {
        this.boletaService = boletaService;
    }

    @Operation(summary = "Crear pedido pendiente de pago (pruebas locales)",
            description = "Reserva inventario y calcula el despacho. Solo disponible en modo de pruebas locales.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BoletaResponse crear(@Valid @RequestBody BoletaRequest request, Authentication autenticacion) {
        return boletaService.crear(request, autenticacion.getName());
    }

    @Operation(summary = "Mis pedidos")
    @GetMapping("/mias")
    public List<BoletaResponse> mias(Authentication autenticacion) {
        return boletaService.listarPorCorreo(autenticacion.getName());
    }

    @Operation(summary = "Listar todos los pedidos (Administrador y Vendedor)")
    @GetMapping
    public List<BoletaResponse> listar() { return boletaService.listar(); }

    @Operation(summary = "Detalle de un pedido (Administrador y Vendedor)")
    @GetMapping("/{id}")
    public BoletaResponse obtener(@PathVariable Long id) { return boletaService.obtener(id); }

    @Operation(summary = "Cambiar estado (Administrador)",
            description = "Cancela pedidos pendientes o avanza pedidos confirmados. No confirma pagos.")
    @PatchMapping("/{id}/estado")
    public BoletaResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoRequest request) {
        return boletaService.cambiarEstado(id, request.estado());
    }
    @Operation(summary = "Registrar seguimiento del despacho (Administrador)")
    @PatchMapping("/{id}/seguimiento")
    public BoletaResponse actualizarSeguimiento(@PathVariable Long id,
                                               @Valid @RequestBody SeguimientoRequest r) {
        return boletaService.actualizarSeguimiento(id, r.codigoSeguimiento());
    }
}
