package com.almaanimal.api.repository;
import com.almaanimal.api.model.TarifaEnvio;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TarifaEnvioRepository extends JpaRepository<TarifaEnvio, String> {
    List<TarifaEnvio> findAllByOrderByRegionNombreAsc();
    List<TarifaEnvio> findByActivoTrueOrderByRegionNombreAsc();
}
