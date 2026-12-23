package com.almaanimal.api.model;

/** Alcance comercial temporal. No modifica ni elimina registros. */
public final class CatalogoLanzamiento {
    private CatalogoLanzamiento() {}

    public static boolean categoriaVisible(Categoria c, boolean soloFloral) {
        return c != null && c.isActivo() && (!soloFloral || "FLORAL".equals(c.getGrupo()));
    }

    public static boolean productoVisible(Producto p, boolean soloFloral) {
        return p != null && p.isActivo() && (!soloFloral ||
                ("FLORAL".equals(p.getTipoProducto()) && categoriaVisible(p.getCategoria(), true)));
    }
}
