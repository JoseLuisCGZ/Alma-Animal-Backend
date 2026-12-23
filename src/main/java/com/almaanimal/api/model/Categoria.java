package com.almaanimal.api.model;

import jakarta.persistence.*;

@Entity
@Table(name = "categorias")
public class Categoria {

    @Column(name = "caracteristicas", columnDefinition = "TEXT")
    private String caracteristicasJson;

    public java.util.List<Caracteristicas.Definicion> getCaracteristicas() {
        return Caracteristicas.definiciones(caracteristicasJson);
    }
    public void setCaracteristicas(java.util.List<Caracteristicas.Definicion> datos) {
        this.caracteristicasJson = Caracteristicas.escribir(datos);
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String nombre;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(nullable = false)
    private Integer orden = 0;

    @Column(nullable = false, length = 16)
    private String grupo = "OTROS";

    @Column(length = 7)
    private String color;

    @Column(length = 250)
    private String descripcion;

    public String getGrupo() { return grupo; }
    public void setGrupo(String grupo) { this.grupo = grupo; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public Integer getOrden() { return orden; }
    public void setOrden(Integer orden) { this.orden = orden; }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public String getNombre() { return nombre; }

    public void setNombre(String nombre) { this.nombre = nombre; }
}
