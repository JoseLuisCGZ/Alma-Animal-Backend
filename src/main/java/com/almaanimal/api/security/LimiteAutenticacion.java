package com.almaanimal.api.security;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongSupplier;

/** Limite por IP y familia de operacion. Estado local, acotado y sincronizado. */
final class LimiteAutenticacion {
    enum Operacion {
        LOGIN(15, Duration.ofMinutes(5)),
        REGISTRO(5, Duration.ofMinutes(10)),
        CORREO(5, Duration.ofMinutes(10)),
        CONFIRMAR(10, Duration.ofMinutes(10)),
        CLAVE(5, Duration.ofMinutes(10));

        final int maximo;
        final long ventana;
        Operacion(int maximo, Duration ventana) {
            this.maximo = maximo;
            this.ventana = ventana.toNanos();
        }
    }

    private record Clave(String ip, Operacion operacion) {}
    private record Ventana(long inicio, int cantidad) {}
    private static final long LIMPIEZA = Duration.ofMinutes(1).toNanos();
    private final Map<Clave, Ventana> ventanas = new HashMap<>();
    private final LongSupplier reloj;
    private final int capacidad;
    private long ultimaLimpieza;

    LimiteAutenticacion() { this(System::nanoTime, 10_000); }

    LimiteAutenticacion(LongSupplier reloj, int capacidad) {
        this.reloj = Objects.requireNonNull(reloj);
        if (capacidad < 1) throw new IllegalArgumentException("Capacidad invalida");
        this.capacidad = capacidad;
        this.ultimaLimpieza = reloj.getAsLong();
    }

    // 0 = permitido; positivo = segundos hasta el siguiente intento.
    synchronized int segundosEspera(String ip, Operacion operacion) {
        long ahora = reloj.getAsLong();
        if (ahora - ultimaLimpieza >= LIMPIEZA) {
            ventanas.entrySet().removeIf(e ->
                    ahora - e.getValue().inicio() >= e.getKey().operacion().ventana);
            ultimaLimpieza = ahora;
        }
        Clave clave = new Clave(ip, operacion);
        Ventana previa = ventanas.get(clave);
        if (previa == null || ahora - previa.inicio() >= operacion.ventana) {
            if (previa == null && ventanas.size() >= capacidad) return 60;
            ventanas.put(clave, new Ventana(ahora, 1));
            return 0;
        }
        if (previa.cantidad() >= operacion.maximo) {
            long restante = operacion.ventana - (ahora - previa.inicio());
            return (int) Math.max(1, (restante + 999_999_999L) / 1_000_000_000L);
        }
        ventanas.put(clave, new Ventana(previa.inicio(), previa.cantidad() + 1));
        return 0;
    }
}
