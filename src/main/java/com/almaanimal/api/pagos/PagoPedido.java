package com.almaanimal.api.pagos;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pagos_pedido")
public class PagoPedido {
    @Id @Column(name = "pedido_id") Long pedidoId;
    @Column(nullable = false, unique = true, length = 64) String referencia;
    @Column(nullable = false, unique = true, length = 36) String idempotencia;
    @Column(name = "orden_mp", unique = true, length = 90) String ordenMp;
    @Column(nullable = false, precision = 12, scale = 2) BigDecimal total;
    @Column(precision = 12, scale = 2) BigDecimal pagado;
    @Column(nullable = false, length = 3) String moneda = "CLP";
    @Column(nullable = false, length = 40) String estado;
    @Column(name = "detalle_estado", length = 100) String detalleEstado;
    @Column(name = "checkout_url", length = 2048) String checkoutUrl;
    @Column(name = "creado_utc", nullable = false) LocalDateTime creadoUtc;
    @Column(name = "actualizado_utc", nullable = false) LocalDateTime actualizadoUtc;
    protected PagoPedido() {}
}
