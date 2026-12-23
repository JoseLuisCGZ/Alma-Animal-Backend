package com.almaanimal.api.repository;

import com.almaanimal.api.model.Categoria;
import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    Optional<Categoria> findByNombreIgnoreCase(String nombre);
    List<Categoria> findAllByOrderByOrdenAscNombreAscIdAsc();
    List<Categoria> findByActivoTrueOrderByOrdenAscNombreAscIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Categoria c WHERE c.id = :id")
    Optional<Categoria> buscarParaEditar(@Param("id") Long id);

    // Lectura actual de MySQL bajo bloqueo. No reutiliza una entidad cargada
    // antes de que otra transaccion cambiara la visibilidad de la categoria.
    @Query(value = "SELECT id FROM categorias WHERE id = :id AND activo = TRUE FOR UPDATE", nativeQuery = true)
    Optional<Long> bloquearActiva(@Param("id") Long id);

    @Query(value = "SELECT grupo FROM categorias WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<String> grupoActualParaProducto(@Param("id") Long id);

    @Query(value = "SELECT COALESCE(caracteristicas, '[]') FROM categorias WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<String> caracteristicasActualesParaProducto(@Param("id") Long id);
}
