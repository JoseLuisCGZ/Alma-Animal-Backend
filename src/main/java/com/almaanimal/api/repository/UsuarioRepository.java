package com.almaanimal.api.repository;
import com.almaanimal.api.model.Usuario;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByCorreoIgnoreCase(String correo);
    boolean existsByCorreoIgnoreCase(String correo);
    boolean existsByRun(String run);
    boolean existsByCorreoIgnoreCaseAndIdNot(String correo, Long id);
    boolean existsByRunAndIdNot(String run, Long id);
    Optional<Usuario> findByGoogleSub(String googleSub);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Usuario u WHERE LOWER(u.correo) = LOWER(:correo)")
    Optional<Usuario> buscarCorreoParaVincular(@Param("correo") String correo);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Usuario u WHERE u.id = :id")
    Optional<Usuario> buscarParaAdministrar(@Param("id") Long id);
}
