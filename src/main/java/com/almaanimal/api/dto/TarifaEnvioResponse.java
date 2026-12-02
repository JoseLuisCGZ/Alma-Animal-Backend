package com.almaanimal.api.dto;
import com.almaanimal.api.model.TarifaEnvio;
import java.math.BigDecimal;

public record TarifaEnvioResponse(String regionCodigo, String regionNombre,
                                 BigDecimal costo, boolean activo) {
    public static TarifaEnvioResponse from(TarifaEnvio t) {
        return new TarifaEnvioResponse(t.getRegionCodigo(), t.getRegionNombre(),
                t.getCosto(), t.isActivo());
    }
}
