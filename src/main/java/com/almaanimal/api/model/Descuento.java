package com.almaanimal.api.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Entity
@Table(name = "descuentos")
public class Descuento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 20)
    private String codigo;
    @Column(nullable = false)
    private Integer porcentaje;
    @Column(nullable = false)
    private boolean activo = true;
    @Column(name = "fecha_inicio")
    private LocalDateTime fechaInicio;
    @Column(name = "fecha_fin")
    private LocalDateTime fechaFin;

    @Column(name = "limite_total")
    private Integer limiteTotal;
    @Column(name = "limite_cliente")
    private Integer limiteCliente;
    @Column(name = "compra_minima", precision = 12, scale = 2)
    private BigDecimal compraMinima;

    public Integer getLimiteTotal() { return limiteTotal; }
    public void setLimiteTotal(Integer valor) { limiteTotal = valor; }
    public Integer getLimiteCliente() { return limiteCliente; }
    public void setLimiteCliente(Integer valor) { limiteCliente = valor; }
    public BigDecimal getCompraMinima() { return compraMinima; }
    public void setCompraMinima(BigDecimal valor) { compraMinima = valor; }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Integer getPorcentaje() { return porcentaje; }
    public void setPorcentaje(Integer porcentaje) { this.porcentaje = porcentaje; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public LocalDateTime getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDateTime fechaInicio) { this.fechaInicio = fechaInicio; }
    public LocalDateTime getFechaFin() { return fechaFin; }
    public void setFechaFin(LocalDateTime fechaFin) { this.fechaFin = fechaFin; }

    public boolean vigenteEn(LocalDateTime ahora) {
        return activo && (fechaInicio == null || !ahora.isBefore(fechaInicio))
                && (fechaFin == null || ahora.isBefore(fechaFin));
    }
}
