package com.almaanimal.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductoRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "El nombre admite hasta 100 caracteres")
        String nombre,

        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = 500, message = "La descripción admite hasta 500 caracteres")
        String descripcion,

        @NotNull(message = "El precio es obligatorio")
        @DecimalMin(value = "0.0", message = "El precio no puede ser negativo")
        @Digits(
                integer = 10,
                fraction = 0,
                message = "El precio debe expresarse en pesos enteros"
        )
        BigDecimal precio,

        @DecimalMin(value = "0.0", message = "El precio anterior no puede ser negativo")
        @Digits(
                integer = 10,
                fraction = 0,
                message = "El precio anterior debe expresarse en pesos enteros"
        )
        BigDecimal precioAnterior,

        @Size(max = 20, message = "El descuento admite hasta 20 caracteres")
        String descuento,

        @NotNull(message = "El stock es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,

        @Min(value = 0, message = "El stock crítico no puede ser negativo")
        Integer stockCritico,

        @NotBlank(message = "La categoría es obligatoria")
        @Size(max = 50)
        String categoria,

        @Size(max = 255, message = "La ruta de imagen admite hasta 255 caracteres")
        String imagen,

        @Size(max = 2000, message = "El propósito admite hasta 2000 caracteres")
        String proposito,

        @Size(max = 2000, message = "Los ingredientes admiten hasta 2000 caracteres")
        String ingredientes,

        @Size(max = 2000, message = "El modo de uso admite hasta 2000 caracteres")
        String modoUso,

        @Size(max = 2000, message = "La advertencia admite hasta 2000 caracteres")
        String advertencia,

        @Min(value = 1, message = "El contenido debe ser mayor a cero")
        Integer contenidoMl,

        Boolean activo,

        Boolean destacado,

        @Min(value = 0, message = "El stock original no puede ser negativo")
        Integer stockOriginal,

        @Size(max = 16)
        String tipoProducto,

        @Size(max = 120)
        String material,

        @Size(max = 120)
        String tamanio,

        @Size(max = 120)
        String color,

        @Size(max = 12)
        java.util.List<com.almaanimal.api.model.Caracteristicas.Valor> caracteristicas,
        com.almaanimal.api.model.VariantesBorrador.Config variantesBorrador
) {
    public ProductoRequest(String nombre, String descripcion, BigDecimal precio,
            BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String categoria, String imagen, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            Boolean activo, Boolean destacado, Integer stockOriginal,
            String tipoProducto, String material, String tamanio, String color,
            java.util.List<com.almaanimal.api.model.Caracteristicas.Valor> caracteristicas) {
        this(nombre, descripcion, precio, precioAnterior, descuento, stock, stockCritico, categoria, imagen,
                proposito, ingredientes, modoUso, advertencia, contenidoMl, activo, destacado, stockOriginal,
                tipoProducto, material, tamanio, color, caracteristicas, null);
    }
    public ProductoRequest(String nombre, String descripcion, BigDecimal precio,
            BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String categoria, String imagen, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            Boolean activo, Boolean destacado, Integer stockOriginal,
            String tipoProducto, String material, String tamanio, String color) {
        this(nombre, descripcion, precio, precioAnterior, descuento, stock, stockCritico, categoria, imagen,
                proposito, ingredientes, modoUso, advertencia, contenidoMl, activo, destacado, stockOriginal,
                tipoProducto, material, tamanio, color, null);
    }

    // Compatibilidad con las solicitudes y pruebas anteriores.
    public ProductoRequest(String nombre, String descripcion, BigDecimal precio,
            BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String categoria, String imagen, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            Boolean activo, Boolean destacado, Integer stockOriginal) {
        this(nombre, descripcion, precio, precioAnterior, descuento, stock,
                stockCritico, categoria, imagen, proposito, ingredientes, modoUso,
                advertencia, contenidoMl, activo, destacado, stockOriginal, "FLORAL", null, null, null);
    }

    @AssertTrue(message = "Ficha inválida: los preparados requieren volumen y advertencia; los accesorios no llevan volumen ni campos florales.")
    public boolean isFichaValida() {
        if ("FLORAL".equals(tipoProducto)) {
            return contenidoMl != null && contenidoMl > 0 && !vacio(advertencia)
                    && vacio(material) && vacio(tamanio) && vacio(color);
        }
        if ("ACCESORIO".equals(tipoProducto)) {
            return contenidoMl == null && vacio(proposito) && vacio(ingredientes) && vacio(modoUso);
        }
        return false;
    }

    private static boolean vacio(String valor) { return valor == null || valor.isBlank(); }


    // Compatibilidad con las llamadas Java existentes (altas y pruebas).
    public ProductoRequest(String nombre, String descripcion, BigDecimal precio,
            BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String categoria, String imagen, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            Boolean activo, Boolean destacado) {
        this(nombre, descripcion, precio, precioAnterior, descuento, stock,
                stockCritico, categoria, imagen, proposito, ingredientes, modoUso,
                advertencia, contenidoMl, activo, destacado, null);
    }

    public ProductoRequest {
        tipoProducto = tipoProducto == null ? "FLORAL" : tipoProducto;
        precio = normalizarPrecio(precio);
        precioAnterior = normalizarPrecio(precioAnterior);
    }

    private static BigDecimal normalizarPrecio(BigDecimal valor) {

        if (valor != null
                && valor.scale() > 0
                && valor.stripTrailingZeros().scale() <= 0) {

            return valor.setScale(0);
        }

        return valor;
    }
}