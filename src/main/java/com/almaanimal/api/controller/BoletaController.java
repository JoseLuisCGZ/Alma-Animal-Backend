package com.almaanimal.api.controller;

import com.almaanimal.api.dto.BoletaRequest;
import com.almaanimal.api.dto.BoletaResponse;
import com.almaanimal.api.dto.EstadoRequest;
import com.almaanimal.api.dto.SeguimientoRequest;
import com.almaanimal.api.exception.BusinessException;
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
    public BoletaController(BoletaService boletaService) { this.boletaService = boletaService; }

    @Operation(summary = "Crear pedido pendiente de pago (pruebas locales)", description = "Reserva inventario y calcula el despacho. Solo disponible en modo de pruebas locales.")
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public BoletaResponse crear(@Valid @RequestBody BoletaRequest request, Authentication autenticacion) {
        return boletaService.crear(request, autenticacion.getName());
    }

    @Operation(summary = "Recuperar una solicitud de compra propia", description = "Consulta de solo lectura; no crea pedidos ni reserva inventario.")
    @GetMapping("/mias/solicitud/{clave}")
    public BoletaResponse recuperarSolicitud(@PathVariable String clave, Authentication autenticacion) {
        return boletaService.recuperarSolicitud(clave, autenticacion.getName());
    }

    @Operation(summary = "Mis pedidos")
    @GetMapping("/mias")
    public List<BoletaResponse> mias(Authentication autenticacion) { return boletaService.listarPorCorreo(autenticacion.getName()); }

    @Operation(summary = "Listar todos los pedidos (Administrador y Vendedor)")
    @GetMapping
    public List<BoletaResponse> listar() { return boletaService.listar(); }

    @Operation(summary = "Detalle de un pedido (Administrador y Vendedor)")
    @GetMapping("/{id}")
    public BoletaResponse obtener(@PathVariable Long id) { return boletaService.obtener(id); }

    @Operation(summary = "Cambiar estado de despacho (Administrador y Vendedor)", description = "Solo Administrador cancela reservas. Ningún rol confirma pagos manualmente.")
    @PatchMapping("/{id}/estado")
    public BoletaResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoRequest request, Authentication auth) {
        boolean admin = auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
        if (!admin && !List.of("En preparación", "Enviado", "Entregado").contains(request.estado())) {
            throw new BusinessException("Solo la administración puede cancelar reservas. No tienes permisos para este estado.", HttpStatus.FORBIDDEN);
        }
        return boletaService.cambiarEstado(id, request.estado());
    }

    @Operation(summary = "Registrar seguimiento del despacho (Administrador y Vendedor)")
    @PatchMapping("/{id}/seguimiento")
    public BoletaResponse actualizarSeguimiento(@PathVariable Long id, @Valid @RequestBody SeguimientoRequest r) {
        return boletaService.actualizarSeguimiento(id, r.codigoSeguimiento());
    }
}
