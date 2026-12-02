package com.almaanimal.api.controller;
import com.almaanimal.api.dto.*;
import com.almaanimal.api.service.TarifaEnvioService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/envios")
@Tag(name = "Envíos", description = "Tarifas regionales de despacho")
public class EnvioController {
    private final TarifaEnvioService servicio;
    public EnvioController(TarifaEnvioService servicio) { this.servicio = servicio; }

    @GetMapping("/tarifas")
    @Operation(summary = "Consultar tarifas activas (público)")
    public List<TarifaEnvioResponse> listarActivas() { return servicio.listarActivas(); }

    @GetMapping("/tarifas/{region}")
    @Operation(summary = "Cotizar despacho a una región (público)")
    public TarifaEnvioResponse cotizar(@PathVariable String region) { return servicio.cotizar(region); }

    @GetMapping("/admin/tarifas")
    @Operation(summary = "Listar todas las regiones (Administrador)")
    public List<TarifaEnvioResponse> listarTodas() { return servicio.listarTodas(); }

    @PutMapping("/admin/tarifas/{regionCodigo}")
    @Operation(summary = "Configurar tarifa regional (Administrador)")
    public TarifaEnvioResponse actualizar(@PathVariable String regionCodigo,
                                         @Valid @RequestBody TarifaEnvioRequest r) {
        return servicio.actualizar(regionCodigo, r);
    }
}
