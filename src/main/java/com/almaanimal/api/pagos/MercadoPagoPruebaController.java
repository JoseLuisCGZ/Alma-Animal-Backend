package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pagos/prueba")
@Profile("local & !prod")
@ConditionalOnProperty(name = "app.payments.mercadopago.local-test-enabled", havingValue = "true")
@Tag(name = "Mercado Pago - diagnóstico local")
public class MercadoPagoPruebaController {
    private final MercadoPagoPruebaService servicio;
    public MercadoPagoPruebaController(MercadoPagoPruebaService servicio) { this.servicio = servicio; }

    @PostMapping("/orden")
    @Operation(summary = "Crear orden ficticia de 1000 CLP (solo administrador local)")
    public ResponseEntity<MercadoPagoPruebaService.OrdenPrueba> crear(
            @Valid @RequestBody Intento request, Authentication auth) {
        verificarAdmin(auth);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(servicio.crear(request.intento()));
    }

    @GetMapping("/orden/{id}")
    @Operation(summary = "Consultar una orden ficticia directamente en Mercado Pago")
    public ResponseEntity<MercadoPagoPruebaService.OrdenPrueba> consultar(@PathVariable String id, Authentication auth) {
        verificarAdmin(auth);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(servicio.consultar(id));
    }

    private static void verificarAdmin(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || auth.getAuthorities().stream()
                .noneMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()))) {
            throw new BusinessException("Solo un administrador puede ejecutar este diagnóstico.", HttpStatus.FORBIDDEN);
        }
    }

    public record Intento(@NotNull UUID intento) {}
}
