package com.almaanimal.api.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "productos")
public class Producto {

    @Column(name = "caracteristicas", columnDefinition = "TEXT")
    private String caracteristicasJson;

    public java.util.List<Caracteristicas.Valor> getCaracteristicas() {
        return Caracteristicas.valores(caracteristicasJson);
    }
    public void setCaracteristicas(java.util.List<Caracteristicas.Valor> datos) {
        this.caracteristicasJson = Caracteristicas.escribir(datos);
    }

    @Column(name = "variantes_borrador", columnDefinition = "TEXT")
    private String variantesBorradorJson;

    public VariantesBorrador.Config getVariantesBorrador() { return VariantesBorrador.leer(variantesBorradorJson); }
    public void setVariantesBorrador(VariantesBorrador.Config config) { this.variantesBorradorJson = VariantesBorrador.escribir(config); }

    @Id
    @Column(length = 100)
    private String id;

    @Column(nullable = false, unique = true, length = 50)
    private String codigo;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(length = 500)
    private String descripcion;

    @Column(columnDefinition = "TEXT")
    private String proposito;

    @Column(columnDefinition = "TEXT")
    private String ingredientes;

    @Column(name = "modo_uso", columnDefinition = "TEXT")
    private String modoUso;

    @Column(columnDefinition = "TEXT")
    private String advertencia;

    @Column(name = "contenido_ml")
    private Integer contenidoMl = 30;

    @Column(name = "tipo_producto", nullable = false, length = 16)
    private String tipoProducto = "FLORAL";

    @Column(length = 120)
    private String material;

    @Column(length = 120)
    private String tamanio;

    @Column(length = 120)
    private String color;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precio;

    @Column(name = "precio_anterior", precision = 12, scale = 2)
    private BigDecimal precioAnterior;

    @Column(length = 20)
    private String descuento;

    @Column(nullable = false)
    private Integer stock = 0;

    @Column(name = "stock_critico")
    private Integer stockCritico = 3;

    @Column(length = 255)
    private String imagen;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(nullable = false)
    private boolean destacado = false;

    @ManyToOne(optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getCodigo() { return codigo; }

    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getNombre() { return nombre; }

    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getProposito() { return proposito; }

    public void setProposito(String proposito) {
        this.proposito = proposito;
    }

    public String getIngredientes() { return ingredientes; }

    public void setIngredientes(String ingredientes) {
        this.ingredientes = ingredientes;
    }

    public String getModoUso() { return modoUso; }

    public void setModoUso(String modoUso) {
        this.modoUso = modoUso;
    }

    public String getAdvertencia() { return advertencia; }

    public void setAdvertencia(String advertencia) {
        this.advertencia = advertencia;
    }

    public String getTipoProducto() { return tipoProducto; }
    public void setTipoProducto(String tipoProducto) { this.tipoProducto = tipoProducto; }
    public String getMaterial() { return material; }
    public void setMaterial(String material) { this.material = material; }
    public String getTamanio() { return tamanio; }
    public void setTamanio(String tamanio) { this.tamanio = tamanio; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public Integer getContenidoMl() { return contenidoMl; }

    public void setContenidoMl(Integer contenidoMl) {
        this.contenidoMl = contenidoMl;
    }

    public BigDecimal getPrecio() { return precio; }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public BigDecimal getPrecioAnterior() { return precioAnterior; }

    public void setPrecioAnterior(BigDecimal precioAnterior) {
        this.precioAnterior = precioAnterior;
    }

    public String getDescuento() { return descuento; }

    public void setDescuento(String descuento) {
        this.descuento = descuento;
    }

    public Integer getStock() { return stock; }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public Integer getStockCritico() { return stockCritico; }

    public void setStockCritico(Integer stockCritico) {
        this.stockCritico = stockCritico;
    }

    public String getImagen() { return imagen; }

    public void setImagen(String imagen) {
        this.imagen = imagen;
    }

    public boolean isActivo() { return activo; }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public boolean isDestacado() { return destacado; }

    public void setDestacado(boolean destacado) {
        this.destacado = destacado;
    }

    public Categoria getCategoria() { return categoria; }

    public void setCategoria(Categoria categoria) {
        this.categoria = categoria;
    }
}