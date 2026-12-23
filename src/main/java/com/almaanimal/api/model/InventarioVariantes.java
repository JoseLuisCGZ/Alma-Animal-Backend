package com.almaanimal.api.model;

import com.almaanimal.api.exception.BusinessException;
import org.springframework.http.HttpStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.Objects;

/** Operaciones bajo el bloqueo pesimista del producto. No abre transacciones ni publica productos. */
public final class InventarioVariantes {
    private InventarioVariantes() {}
    public static String id(String color, String talla) {
        String c = Objects.requireNonNullElse(color, "");
        String t = Objects.requireNonNullElse(talla, "");
        String clave = c.length() + ":" + c + t.length() + ":" + t;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(clave.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static BusinessException conflicto(String mensaje) {
        return new BusinessException(mensaje, HttpStatus.CONFLICT);
    }
    private static VariantesBorrador.Config configuracion(Producto p) {
        var c = p.getVariantesBorrador();
        if (VariantesBorrador.configurado(c) && p.getStock() != VariantesBorrador.stockDisponible(c))
            throw conflicto("El inventario de variantes no coincide con el stock general.");
        return c;
    }
    private static VariantesBorrador.Item buscar(VariantesBorrador.Config c, String varianteId) {
        if (varianteId == null) throw conflicto("Selecciona el color o la talla del producto.");
        return c.items().stream().filter(i -> id(i.color(), i.talla()).equals(varianteId)).findFirst()
                .orElseThrow(() -> conflicto("La variante ya no existe. Actualiza el carrito."));
    }
    /** Devuelve la combinación que debe quedar registrada en el detalle, o null para un producto normal. */
    public static VariantesBorrador.Item comprobar(Producto p, String varianteId, int cantidad) {
        if (cantidad < 1) throw conflicto("Cantidad inválida.");
        var c = configuracion(p);
        if (!VariantesBorrador.configurado(c)) {
            if (varianteId != null) throw conflicto("El producto no admite esa variante.");
            if (p.getStock() < cantidad) throw conflicto("Stock insuficiente para " + p.getNombre());
            return null;
        }
        var item = buscar(c, varianteId);
        if (!item.activo() || item.stock() < cantidad) throw conflicto("Stock insuficiente o variante no disponible para " + p.getNombre());
        return item;
    }
    public static void reservar(Producto p, String varianteId, int cantidad) {
        comprobar(p, varianteId, cantidad);
        cambiar(p, varianteId, -cantidad);
    }
    public static void reponer(Producto p, String varianteId, int cantidad) {
        if (cantidad < 1) throw conflicto("Cantidad de reposición inválida.");
        cambiar(p, varianteId, cantidad);
    }
    private static void cambiar(Producto p, String varianteId, int delta) {
        var c = configuracion(p);
        if (!VariantesBorrador.configurado(c)) {
            if (varianteId != null) throw conflicto("No se puede recuperar la variante del pedido.");
            long stock = (long)p.getStock() + delta;
            if (stock < 0 || stock > Integer.MAX_VALUE) throw conflicto("No se puede actualizar el stock.");
            p.setStock((int)stock);
            return;
        }
        var seleccion = buscar(c, varianteId);
        long stock = (long)seleccion.stock() + delta;
        if (stock < 0 || stock > Integer.MAX_VALUE) throw conflicto("No se puede actualizar el stock de la variante.");
        var items = new ArrayList<VariantesBorrador.Item>(c.items().size());
        long total = 0;
        for (var item : c.items()) {
            var nuevo = item == seleccion ? new VariantesBorrador.Item(item.color(), item.talla(), (int)stock, item.activo()) : item;
            items.add(nuevo);
            if (nuevo.activo()) total += nuevo.stock();
        }
        if (total > Integer.MAX_VALUE) throw conflicto("El stock disponible supera el máximo permitido.");
        p.setVariantesBorrador(new VariantesBorrador.Config(c.usaColores(), c.usaTallas(), c.colores(), c.tallas(), java.util.List.copyOf(items)));
        p.setStock((int)total);
    }
}
