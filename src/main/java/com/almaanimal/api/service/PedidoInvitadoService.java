package com.almaanimal.api.service;

import com.almaanimal.api.dto.BoletaRequest;
import com.almaanimal.api.dto.BoletaResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Pedidos propios del invitado. Cada operación valida y bloquea la sesión. */
@Service
@Profile("local & !prod")
@ConditionalOnProperty(name="app.orders.local-test-enabled", havingValue="true")
public class PedidoInvitadoService {
    private final InvitadoService invitados;
    private final BoletaService pedidos;

    public PedidoInvitadoService(InvitadoService invitados, BoletaService pedidos) {
        this.invitados = invitados;
        this.pedidos = pedidos;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BoletaResponse crear(BoletaRequest request, String token) {
        return pedidos.crearInvitado(request, invitados.bloquearSesion(token));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BoletaResponse obtener(Long id, String token) {
        return pedidos.obtenerInvitado(id, invitados.bloquearSesion(token));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public java.util.List<BoletaResponse> listar(String token) {
        return pedidos.listarInvitado(invitados.bloquearSesion(token));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BoletaResponse recuperar(String clave, String token) {
        return pedidos.recuperarSolicitudInvitado(clave, invitados.bloquearSesion(token));
    }
}
