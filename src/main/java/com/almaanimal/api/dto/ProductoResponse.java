package com.almaanimal.api.dto;

import com.almaanimal.api.model.Producto;
import java.math.BigDecimal;

public record ProductoResponse(

        String id,
        String codigo,
        String nombre,
        String descripcion,
        BigDecimal precio,
        BigDecimal precioAnterior,
        String descuento,
        Integer stock,
        Integer stockCritico,
        String imagen,
        String categoria,
        String proposito,
        String ingredientes,
        String modoUso,
        String advertencia,
        Integer contenidoMl,
        boolean activo,
        boolean destacado,
        String tipoProducto,
        String material,
        String tamanio,
        String color,
        java.util.List<com.almaanimal.api.model.Caracteristicas.Valor> caracteristicas,
        com.almaanimal.api.model.VariantesBorrador.Config variantesBorrador,
        String colorCategoria

) {
    public ProductoResponse(String id, String codigo, String nombre, String descripcion,
            BigDecimal precio, BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String imagen, String categoria, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            boolean activo, boolean destacado, String tipoProducto, String material, String tamanio, String color,
            java.util.List<com.almaanimal.api.model.Caracteristicas.Valor> caracteristicas,
            com.almaanimal.api.model.VariantesBorrador.Config variantesBorrador) {
        this(id, codigo, nombre, descripcion, precio, precioAnterior, descuento, stock, stockCritico, imagen,
                categoria, proposito, ingredientes, modoUso, advertencia, contenidoMl, activo, destacado,
                tipoProducto, material, tamanio, color, caracteristicas, variantesBorrador, null);
    }
    public ProductoResponse(String id, String codigo, String nombre, String descripcion,
            BigDecimal precio, BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String imagen, String categoria, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            boolean activo, boolean destacado, String tipoProducto, String material, String tamanio, String color,
            java.util.List<com.almaanimal.api.model.Caracteristicas.Valor> caracteristicas) {
        this(id, codigo, nombre, descripcion, precio, precioAnterior, descuento, stock, stockCritico, imagen,
                categoria, proposito, ingredientes, modoUso, advertencia, contenidoMl, activo, destacado,
                tipoProducto, material, tamanio, color, caracteristicas, com.almaanimal.api.model.VariantesBorrador.vacio());
    }
    public ProductoResponse(String id, String codigo, String nombre, String descripcion,
            BigDecimal precio, BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String imagen, String categoria, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            boolean activo, boolean destacado, String tipoProducto, String material, String tamanio, String color) {
        this(id, codigo, nombre, descripcion, precio, precioAnterior, descuento, stock, stockCritico, imagen,
                categoria, proposito, ingredientes, modoUso, advertencia, contenidoMl, activo, destacado,
                tipoProducto, material, tamanio, color, java.util.List.of());
    }
    public ProductoResponse(String id, String codigo, String nombre, String descripcion,
            BigDecimal precio, BigDecimal precioAnterior, String descuento, Integer stock,
            Integer stockCritico, String imagen, String categoria, String proposito,
            String ingredientes, String modoUso, String advertencia, Integer contenidoMl,
            boolean activo, boolean destacado) {
        this(id, codigo, nombre, descripcion, precio, precioAnterior, descuento, stock,
                stockCritico, imagen, categoria, proposito, ingredientes, modoUso, advertencia,
                contenidoMl, activo, destacado, "FLORAL", null, null, null);
    }

    public static ProductoResponse from(Producto p) {

        return new ProductoResponse(
                p.getId(),
                p.getCodigo(),
                p.getNombre(),
                p.getDescripcion(),
                p.getPrecio(),
                p.getPrecioAnterior(),
                p.getDescuento(),
                p.getStock(),
                p.getStockCritico(),
                p.getImagen(),
                p.getCategoria().getNombre(),
                p.getProposito(),
                p.getIngredientes(),
                p.getModoUso(),
                p.getAdvertencia(),
                p.getContenidoMl(),
                p.isActivo(),
                p.isDestacado(),
                p.getTipoProducto(),
                p.getMaterial(),
                p.getTamanio(),
                p.getColor(),
                p.getCaracteristicas(),
                p.getVariantesBorrador(),
                p.getCategoria().getColor()
        );
    }
}