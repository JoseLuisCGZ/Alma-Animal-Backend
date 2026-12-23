package com.almaanimal.api.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "pedido_items")
public class DetalleBoleta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Boleta boleta;

    @ManyToOne(optional = false)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @Column(nullable = false)
    private Integer cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precioUnitario;

    @Column(name = "variante_id", length = 64)
    private String varianteId;
    @Column(name = "variante_color", length = 40)
    private String varianteColor;
    @Column(name = "variante_talla", length = 30)
    private String varianteTalla;

    public String getVarianteId() { return varianteId; }
    public void setVarianteId(String varianteId) { this.varianteId = varianteId; }
    public String getVarianteColor() { return varianteColor; }
    public void setVarianteColor(String varianteColor) { this.varianteColor = varianteColor; }
    public String getVarianteTalla() { return varianteTalla; }
    public void setVarianteTalla(String varianteTalla) { this.varianteTalla = varianteTalla; }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public Boleta getBoleta() { return boleta; }

    public void setBoleta(Boleta boleta) { this.boleta = boleta; }

    public Producto getProducto() { return producto; }

    public void setProducto(Producto producto) { this.producto = producto; }

    public Integer getCantidad() { return cantidad; }

    public void setCantidad(Integer cantidad) { this.cantidad = cantidad; }

    public BigDecimal getPrecioUnitario() { return precioUnitario; }

    public void setPrecioUnitario(BigDecimal precioUnitario) { this.precioUnitario = precioUnitario; }
}
