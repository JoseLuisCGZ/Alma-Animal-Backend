package com.almaanimal.api.pagos;

import com.almaanimal.api.exception.BusinessException;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pagos/pedidos")
@Profile("local & !prod")
@ConditionalOnProperty(name = "app.payments.mercadopago.orders-local-enabled", havingValue = "true")
@Tag(name = "Mercado Pago - pedidos de prueba")
public class PagoPedidoController {
    private final PagoPedidoService servicio;
    public PagoPedidoController(PagoPedidoService servicio) { this.servicio = servicio; }
    @GetMapping("/{id}")
    @Operation(summary = "Consultar estado local del pago propio sin crear una orden")
    public ResponseEntity<PagoPedidoService.Vista> estado(@PathVariable Long id, Authentication auth) {
        var vista = servicio.estado(id, cliente(auth));
        return vista == null ? ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build() : respuesta(vista);
    }
    @PostMapping("/{id}/iniciar")
    @Operation(summary = "Crear o recuperar el pago del pedido propio")
    public ResponseEntity<PagoPedidoService.Vista> iniciar(@PathVariable Long id, Authentication auth) {
        return respuesta(servicio.iniciar(id, cliente(auth)));
    }
    @PostMapping("/{id}/sincronizar")
    @Operation(summary = "Verificar el pago y actualizar el pedido propio")
    public ResponseEntity<PagoPedidoService.Vista> sincronizar(@PathVariable Long id, Authentication auth) {
        return respuesta(servicio.sincronizar(id, cliente(auth)));
    }
    @PostMapping("/{id}/cancelar")
    @Operation(summary = "Solicitar cancelación y liberar stock solo tras verificarla")
    public ResponseEntity<PagoPedidoService.Vista> cancelar(@PathVariable Long id, Authentication auth) {
        return respuesta(servicio.cancelar(id, cliente(auth)));
    }
    private static String cliente(Authentication a) {
        if (a == null || !a.isAuthenticated() || a.getAuthorities().stream().noneMatch(r -> "ROLE_CLIENTE".equals(r.getAuthority())))
            throw new BusinessException("Solo clientes pueden gestionar sus pagos.", HttpStatus.FORBIDDEN);
        return a.getName();
    }
    private static ResponseEntity<PagoPedidoService.Vista> respuesta(PagoPedidoService.Vista v) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(v);
    }
}
