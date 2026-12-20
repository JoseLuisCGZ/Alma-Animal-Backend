package com.almaanimal.api.controller;

import com.almaanimal.api.service.CuentaCorreoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/correo")
public class CuentaCorreoController {
    public record Solicitud(@NotBlank @Email @Size(max=100) String correo) {}
    public record Confirmacion(@NotBlank @Size(min=43,max=43) String token,
                                @NotBlank @Size(min=12,max=64) String contrasena) {}
    private final CuentaCorreoService servicio;
    public CuentaCorreoController(CuentaCorreoService servicio) { this.servicio=servicio; }
    @PostMapping("/solicitar")
    public ResponseEntity<Void> solicitar(@Valid @RequestBody Solicitud solicitud) {
        servicio.solicitar(solicitud.correo());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @PostMapping("/confirmar")
    public ResponseEntity<Void> confirmar(@Valid @RequestBody Confirmacion solicitud) {
        servicio.confirmar(solicitud.token(),solicitud.contrasena());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
