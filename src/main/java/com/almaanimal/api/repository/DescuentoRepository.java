package com.almaanimal.api.repository;

import com.almaanimal.api.model.Descuento;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface DescuentoRepository extends JpaRepository<Descuento, Long> {
    Optional<Descuento> findByCodigo(String codigo);
}
