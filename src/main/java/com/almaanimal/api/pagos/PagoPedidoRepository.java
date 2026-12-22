package com.almaanimal.api.pagos;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PagoPedidoRepository extends JpaRepository<PagoPedido, Long> {
    @Query("SELECT p.pedidoId FROM PagoPedido p, Boleta b WHERE b.id = p.pedidoId " +
           "AND b.estado = 'Pendiente de pago' AND p.estado <> 'canceled' AND p.ordenMp = :orden")
    java.util.Optional<Long> pedidoPendientePorOrden(@Param("orden") String orden);

    @Query("SELECT p.pedidoId FROM PagoPedido p, Boleta b WHERE b.id = p.pedidoId " +
           "AND b.estado = 'Pendiente de pago' " +
           "AND p.estado <> 'canceled' AND p.pedidoId > :desde ORDER BY p.pedidoId")
    List<Long> pendientesConOrden(@Param("desde") Long desde, Pageable pagina);
}
