package com.almaanimal.api.controller;

import com.almaanimal.api.dto.RegistroRequest;
import com.almaanimal.api.service.RegistroCodigoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/codigo")
public class RegistroCodigoController {
    public record Inicio(String desafio) {}
    public record Reenvio(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String desafio) {}
    public record Confirmacion(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String desafio,
                               @NotBlank @Pattern(regexp="[0-9]{6}") String codigo) {}
    private final RegistroCodigoService servicio;
    public RegistroCodigoController(RegistroCodigoService servicio) {this.servicio=servicio;}
    @PostMapping("/iniciar")
    public ResponseEntity<Inicio> iniciar(@Valid @RequestBody RegistroRequest r) {
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(new Inicio(servicio.iniciar(r)));
    }
    @PostMapping("/reenviar")
    public ResponseEntity<Void> reenviar(@Valid @RequestBody Reenvio r) {
        servicio.reenviar(r.desafio()); return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @PostMapping("/confirmar")
    public ResponseEntity<Void> confirmar(@Valid @RequestBody Confirmacion r) {
        servicio.confirmar(r.desafio(),r.codigo()); return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
