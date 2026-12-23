package com.almaanimal.api.model;

import com.almaanimal.api.exception.BusinessException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import java.math.BigDecimal;
import java.util.*;

/** Campos complementarios: las definiciones y los valores nunca son HTML. */
public final class Caracteristicas {
    private Caracteristicas() {}
    private static final ObjectMapper JSON = new ObjectMapper();
    public record Definicion(String clave, String nombre, String tipo, String unidad, boolean obligatorio) {}
    public record Valor(String clave, String nombre, String unidad, String valor) {}

    public static List<Definicion> definiciones(String json) {
        return leer(json, new TypeReference<List<Definicion>>() {});
    }
    public static List<Valor> valores(String json) {
        return leer(json, new TypeReference<List<Valor>>() {});
    }
    private static <T> List<T> leer(String json, TypeReference<List<T>> tipo) {
        if (json == null || json.isBlank()) return List.of();
        try { return List.copyOf(JSON.readValue(json, tipo)); }
        catch (Exception ex) { throw new IllegalStateException("Características almacenadas inválidas", ex); }
    }
    public static String escribir(List<?> valores) {
        try { return JSON.writeValueAsString(valores == null ? List.of() : valores); }
        catch (Exception ex) { throw new IllegalStateException("No se pudieron guardar las características", ex); }
    }
    private static BusinessException invalida(String mensaje) {
        return new BusinessException(mensaje, HttpStatus.BAD_REQUEST);
    }
    private static String texto(String v) { return v == null ? "" : v.strip(); }

    public static List<Definicion> validarDefiniciones(List<Definicion> entrada) {
        if (entrada == null || entrada.size() > 12) throw invalida("Se permiten hasta 12 características complementarias.");
        Set<String> claves = new HashSet<>(), nombres = new HashSet<>();
        List<Definicion> salida = new ArrayList<>();
        for (Definicion d : entrada) {
            if (d == null) throw invalida("Característica inválida.");
            String clave = texto(d.clave()), nombre = texto(d.nombre()), unidad = texto(d.unidad());
            if (!clave.matches("[a-z0-9_]{1,40}") || nombre.isEmpty() || nombre.length() > 60 || unidad.length() > 16
                    || d.tipo() == null || !Set.of("TEXTO", "NUMERO", "TEXTO_LARGO").contains(d.tipo())
                    || !claves.add(clave) || !nombres.add(nombre.toLowerCase(Locale.ROOT)))
                throw invalida("Revisa el nombre, tipo, unidad y claves de las características; no se admiten duplicados.");
            salida.add(new Definicion(clave, nombre, d.tipo(), unidad, d.obligatorio()));
        }
        return List.copyOf(salida);
    }

    // Con productos asociados, no perder sus valores ni volverlos inválidos.
    public static boolean cambioCompatible(List<Definicion> anteriores, List<Definicion> nuevas) {
        Map<String,Definicion> porClave = new HashMap<>();
        nuevas.forEach(d -> porClave.put(d.clave(), d));
        for (Definicion anterior : anteriores) if (!anterior.equals(porClave.get(anterior.clave()))) return false;
        Set<String> previas = new HashSet<>(); anteriores.forEach(d -> previas.add(d.clave()));
        return nuevas.stream().noneMatch(d -> !previas.contains(d.clave()) && d.obligatorio());
    }

    public static List<Valor> validarValores(List<Definicion> esquema, List<Valor> entrada) {
        if (entrada == null) entrada = List.of();
        if (entrada.size() > 12) throw invalida("Demasiadas características.");
        Set<String> permitidas = new HashSet<>(); esquema.forEach(d -> permitidas.add(d.clave()));
        Map<String,String> datos = new HashMap<>();
        for (Valor v : entrada) {
            if (v == null || !permitidas.contains(v.clave()) || datos.putIfAbsent(v.clave(), texto(v.valor())) != null)
                throw invalida("Hay características desconocidas o repetidas; vuelve a abrir el formulario.");
        }
        List<Valor> salida = new ArrayList<>();
        for (Definicion d : esquema) {
            String valor = datos.getOrDefault(d.clave(), "");
            if (valor.isEmpty()) {
                if (d.obligatorio()) throw invalida("Completa la característica: " + d.nombre());
                continue;
            }
            int max = "TEXTO_LARGO".equals(d.tipo()) ? 500 : 120;
            if (valor.length() > max) throw invalida("Valor demasiado extenso: " + d.nombre());
            if ("NUMERO".equals(d.tipo())) {
                if (!valor.matches("-?[0-9]{1,10}(\\.[0-9]{1,6})?")) throw invalida("Introduce un número válido: " + d.nombre());
                valor = new BigDecimal(valor).stripTrailingZeros().toPlainString();
            }
            // El nombre y la unidad siempre provienen de la categoría, no del cliente.
            salida.add(new Valor(d.clave(), d.nombre(), d.unidad(), valor));
        }
        return List.copyOf(salida);
    }
}
