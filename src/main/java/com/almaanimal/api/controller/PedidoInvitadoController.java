package com.almaanimal.api.controller;

import com.almaanimal.api.dto.BoletaRequest;
import com.almaanimal.api.dto.BoletaResponse;
import com.almaanimal.api.pagos.PagoPedidoService;
import com.almaanimal.api.security.CookiesInvitado;
import com.almaanimal.api.service.InvitadoService;
import com.almaanimal.api.service.PedidoInvitadoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("local & !prod")
@ConditionalOnProperty(name={"app.orders.local-test-enabled", "app.payments.mercadopago.orders-local-enabled"}, havingValue="true")
@RequestMapping("/api/v1/invitados/pedidos")
public class PedidoInvitadoController {
    private final PedidoInvitadoService pedidos;
    private final PagoPedidoService pagos;
    private final InvitadoService invitados;
    private final Environment entorno;
    public PedidoInvitadoController(PedidoInvitadoService pedidos, PagoPedidoService pagos, InvitadoService invitados, Environment entorno) {
        this.pedidos=pedidos; this.pagos=pagos; this.invitados=invitados; this.entorno=entorno;
    }
    private String token(HttpServletRequest r) { return CookiesInvitado.leer(r,entorno); }
    private static <T> ResponseEntity<T> respuesta(T dato) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dato);
    }
    @PostMapping
    public ResponseEntity<BoletaResponse> crear(@Valid @RequestBody BoletaRequest r, HttpServletRequest req) {
        return respuesta(pedidos.crear(r,token(req)));
    }
    @GetMapping
    public ResponseEntity<List<BoletaResponse>> listar(HttpServletRequest req) {
        return respuesta(pedidos.listar(token(req)));
    }
    @GetMapping("/solicitud/{clave}")
    public ResponseEntity<BoletaResponse> recuperar(@PathVariable String clave, HttpServletRequest req) {
        return respuesta(pedidos.recuperar(clave,token(req)));
    }
    @GetMapping("/{id}")
    public ResponseEntity<BoletaResponse> obtener(@PathVariable Long id, HttpServletRequest req) {
        return respuesta(pedidos.obtener(id,token(req)));
    }
    @GetMapping("/{id}/pago")
    public ResponseEntity<PagoPedidoService.Vista> estado(@PathVariable Long id, HttpServletRequest req) {
        var vista=pagos.estadoInvitado(id,token(req),invitados);
        return vista==null ? ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build() : respuesta(vista);
    }
    @PostMapping("/{id}/pago/iniciar")
    public ResponseEntity<PagoPedidoService.Vista> iniciar(@PathVariable Long id, HttpServletRequest req) {
        return respuesta(pagos.iniciarInvitado(id,token(req),invitados));
    }
    @PostMapping("/{id}/pago/sincronizar")
    public ResponseEntity<PagoPedidoService.Vista> sincronizar(@PathVariable Long id, HttpServletRequest req) {
        return respuesta(pagos.sincronizarInvitado(id,token(req),invitados));
    }
    @PostMapping("/{id}/pago/cancelar")
    public ResponseEntity<PagoPedidoService.Vista> cancelar(@PathVariable Long id, HttpServletRequest req) {
        return respuesta(pagos.cancelarInvitado(id,token(req),invitados));
    }
}
