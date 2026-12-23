package com.almaanimal.api.repository;

import com.almaanimal.api.model.Producto;

import jakarta.persistence.LockModeType;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductoRepository
        extends JpaRepository<Producto, String> {

    boolean existsByCodigo(String codigo);
    boolean existsByCategoriaIdAndActivoTrue(Long categoriaId);
    boolean existsByCategoriaId(Long categoriaId);

    // Lectura actual bajo el bloqueo del producto, incluso si existe una instantánea previa.
    @Query(value = "SELECT id FROM pedido_items WHERE producto_id = :id LIMIT 1 FOR UPDATE", nativeQuery = true)
    Optional<Long> referenciaPedidoParaCambioTipo(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Producto p WHERE p.id = :id")
    Optional<Producto> buscarParaActualizarStock(
            @Param("id") String id
    );
}