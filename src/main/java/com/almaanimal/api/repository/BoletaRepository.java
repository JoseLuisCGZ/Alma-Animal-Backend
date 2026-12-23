package com.almaanimal.api.repository;

import com.almaanimal.api.model.Boleta;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoletaRepository extends JpaRepository<Boleta, Long> {
    List<Boleta> findAllByOrderByFechaDesc();
    List<Boleta> findByUsuarioIdOrderByFechaDesc(Long usuarioId);
    long countByUsuarioIdAndEstado(Long usuarioId, String estado);
    long countByCuponAndEstadoNot(String cupon, String estado);
    long countByCuponAndUsuarioIdAndEstadoNot(String cupon, Long usuarioId, String estado);
    Optional<Boleta> findByUsuarioIdAndSolicitudId(Long usuarioId, String solicitudId);
    Optional<Boleta> findByInvitadoIdAndSolicitudId(Long invitadoId, String solicitudId);
    long countByInvitadoIdAndEstado(Long invitadoId, String estado);
    Optional<Boleta> findByIdAndInvitadoId(Long id, Long invitadoId);
    List<Boleta> findTop20ByInvitadoIdOrderByIdDesc(Long invitadoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Boleta b WHERE b.id = :id")
    Optional<Boleta> buscarParaCambiarEstado(@Param("id") Long id);

    @Query("SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END FROM PagoPedido p " +
           "WHERE p.pedidoId = :id AND p.estado <> 'canceled'")
    boolean tienePagoSinCancelar(@Param("id") Long id);

    @Query("SELECT b.id FROM Boleta b WHERE b.estado = 'Pendiente de pago' " +
           "AND b.fechaExpiracion <= :ahora AND NOT EXISTS " +
           "(SELECT p.pedidoId FROM PagoPedido p WHERE p.pedidoId = b.id AND p.estado <> 'canceled') " +
           "ORDER BY b.fechaExpiracion, b.id")
    List<Long> buscarReservasVencidas(@Param("ahora") LocalDateTime ahora, Pageable pagina);
}
