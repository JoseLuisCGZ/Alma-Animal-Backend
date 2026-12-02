package com.almaanimal.api.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "tarifas_envio")
public class TarifaEnvio {
    @Id
    @Column(name = "region_codigo", length = 40)
    private String regionCodigo;
    @Column(name = "region_nombre", nullable = false, length = 100)
    private String regionNombre;
    @Column(precision = 12, scale = 2)
    private BigDecimal costo;
    @Column(nullable = false)
    private boolean activo;

    public String getRegionCodigo() { return regionCodigo; }
    public void setRegionCodigo(String regionCodigo) { this.regionCodigo = regionCodigo; }
    public String getRegionNombre() { return regionNombre; }
    public void setRegionNombre(String regionNombre) { this.regionNombre = regionNombre; }
    public BigDecimal getCosto() { return costo; }
    public void setCosto(BigDecimal costo) { this.costo = costo; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
