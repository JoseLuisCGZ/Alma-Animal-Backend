package com.almaanimal.api.repository;

import com.almaanimal.api.model.Descuento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface DescuentoRepository extends JpaRepository<Descuento, Long> {
    // La reserva mantiene este bloqueo hasta confirmar o revertir su transacción.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Descuento> findByCodigo(String codigo);
    boolean existsByCodigo(String codigo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Descuento d WHERE d.id = :id")
    Optional<Descuento> buscarParaActualizar(@Param("id") Long id);
}
