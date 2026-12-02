package com.almaanimal.api.service;
import com.almaanimal.api.dto.TarifaEnvioRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.TarifaEnvio;
import com.almaanimal.api.repository.TarifaEnvioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TarifaEnvioServiceTest {
    @Mock TarifaEnvioRepository repository;
    @InjectMocks TarifaEnvioService servicio;
    private TarifaEnvio tarifa(boolean activo) {
        TarifaEnvio t = new TarifaEnvio();
        t.setRegionCodigo("metropolitana"); t.setRegionNombre("Región Metropolitana de Santiago");
        t.setActivo(activo); return t;
    }
    @Test void normalizaNombresYCodigos() {
        assertEquals("metropolitana", TarifaEnvioService.normalizarRegion("Región Metropolitana de Santiago"));
        assertEquals("valparaiso", TarifaEnvioService.normalizarRegion("Región de Valparaíso"));
        assertEquals("los-rios", TarifaEnvioService.normalizarRegion("Región de Los Ríos"));
        assertEquals("arica-parinacota", TarifaEnvioService.normalizarRegion("Arica y Parinacota"));
    }
    @Test void cotizaTarifaActiva() {
        TarifaEnvio t = tarifa(true); t.setCosto(new BigDecimal("3990"));
        when(repository.findById("metropolitana")).thenReturn(Optional.of(t));
        assertEquals(new BigDecimal("3990"), servicio.cotizar("Región Metropolitana").costo());
    }
    @Test void rechazaTarifaInactiva() {
        when(repository.findById("metropolitana")).thenReturn(Optional.of(tarifa(false)));
        assertThrows(BusinessException.class, () -> servicio.cotizar("metropolitana"));
    }
    @Test void noActivaSinCosto() {
        when(repository.findById("metropolitana")).thenReturn(Optional.of(tarifa(false)));
        assertThrows(BusinessException.class, () -> servicio.actualizar("metropolitana", new TarifaEnvioRequest(null, true)));
        verify(repository, never()).save(any());
    }
    @Test void permiteCostoCeroExplicito() {
        TarifaEnvio t = tarifa(false);
        when(repository.findById("metropolitana")).thenReturn(Optional.of(t));
        when(repository.save(t)).thenReturn(t);
        assertTrue(servicio.actualizar("metropolitana", new TarifaEnvioRequest(BigDecimal.ZERO, true)).activo());
    }
}
