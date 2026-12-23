package com.almaanimal.api.pagos;

/** La separación es deliberada: no convertir una orden de prueba en una orden real. */
public enum EntornoMercadoPago {
    PRUEBA, PRODUCCION;

    public boolean idValido(String id) {
        if (id == null) return false;
        return this == PRUEBA ? id.matches("ORDTST[A-Z0-9]{10,80}")
                : id.matches("ORD(?!TST)[A-Z0-9]{10,80}");
    }

    public boolean coincideModo(Boolean liveMode) {
        return liveMode != null && liveMode == (this == PRODUCCION);
    }
}
