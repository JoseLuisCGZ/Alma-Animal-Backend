package com.almaanimal.api.service;

import com.almaanimal.api.dto.*;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.exception.ResourceNotFoundException;
import com.almaanimal.api.model.TarifaEnvio;
import com.almaanimal.api.repository.TarifaEnvioRepository;
import java.text.Normalizer;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TarifaEnvioService {
    private final TarifaEnvioRepository repository;
    public TarifaEnvioService(TarifaEnvioRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public List<TarifaEnvioResponse> listarActivas() {
        return repository.findByActivoTrueOrderByRegionNombreAsc().stream()
                .map(TarifaEnvioResponse::from).toList();
    }
    @Transactional(readOnly = true)
    public List<TarifaEnvioResponse> listarTodas() {
        return repository.findAllByOrderByRegionNombreAsc().stream()
                .map(TarifaEnvioResponse::from).toList();
    }
    @Transactional
    public TarifaEnvioResponse actualizar(String codigo, TarifaEnvioRequest r) {
        TarifaEnvio tarifa = repository.findById(codigo)
                .orElseThrow(() -> new ResourceNotFoundException("Región no encontrada"));
        BigDecimal costo = r.costo();
        if (r.activo() == null || (Boolean.TRUE.equals(r.activo()) && costo == null)
                || (costo != null && (costo.signum() < 0 || costo.stripTrailingZeros().scale() > 0
                || costo.compareTo(new BigDecimal("9999999999")) > 0))) {
            throw new BusinessException("Configura un costo válido en pesos enteros antes de activar la tarifa",
                    HttpStatus.BAD_REQUEST);
        }
        tarifa.setCosto(costo);
        tarifa.setActivo(r.activo());
        return TarifaEnvioResponse.from(repository.save(tarifa));
    }
    @Transactional(readOnly = true)
    public TarifaEnvioResponse cotizar(String region) {
        return repository.findById(normalizarRegion(region))
                .filter(t -> t.isActivo() && t.getCosto() != null)
                .map(TarifaEnvioResponse::from)
                .orElseThrow(() -> new BusinessException("No hay tarifa de despacho activa para esa región",
                        HttpStatus.BAD_REQUEST));
    }
    // Acepta códigos estables y algunas variantes de nombres heredadas.
    static String normalizarRegion(String region) {
        if (region == null) return "";
        String s = Normalizer.normalize(region.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replace("’", "").replace("'", "")
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        s = s.replaceFirst("^region-(de-la-|del-|de-|los-|las-)?", "");
        return switch (s) {
            case "arica-y-parinacota" -> "arica-parinacota";
            case "metropolitana-de-santiago", "metropolitana-santiago" -> "metropolitana";
            case "libertador-general-bernardo-ohiggins", "libertador-bernardo-ohiggins", "ohiggins" -> "ohiggins";
            case "la-araucania" -> "araucania";
            case "rios" -> "los-rios";
            case "lagos" -> "los-lagos";
            case "bio-bio" -> "biobio";
            case "aysen-del-general-carlos-ibanez-del-campo" -> "aysen";
            case "magallanes-y-de-la-antartica-chilena", "magallanes-y-la-antartica-chilena" -> "magallanes";
            default -> s;
        };
    }
}
