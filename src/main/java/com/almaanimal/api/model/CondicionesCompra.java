package com.almaanimal.api.model;

/** Identifica exactamente el borrador mostrado en el checkout; no autoriza ventas reales. */
public final class CondicionesCompra {
    public static final String VERSION = "borrador-2026-12-23";
    private CondicionesCompra() {}

    public static boolean aceptacionValida(Boolean aceptada, String version) {
        return Boolean.TRUE.equals(aceptada) && VERSION.equals(version);
    }
}
