package com.almaanimal.api.model;

import com.almaanimal.api.exception.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import java.util.*;

/** Configuración administrativa temporal. No autoriza ventas ni reservas. */
public final class VariantesBorrador {
    private VariantesBorrador() {}
    private static final ObjectMapper JSON = new ObjectMapper();
    public record Color(String nombre, String hex) {}
    public record Item(String color, String talla, Integer stock, boolean activo) {}
    public record Config(boolean usaColores, boolean usaTallas, List<Color> colores,
                         List<String> tallas, List<Item> items) {}
    private record Clave(String color, String talla) {}
    public static Config vacio() { return new Config(false, false, List.of(), List.of(), List.of()); }
    public static boolean configurado(Config c) { return c != null && (c.usaColores() || c.usaTallas()); }
    private static BusinessException invalido(String mensaje) { return new BusinessException(mensaje, HttpStatus.BAD_REQUEST); }
    private static String texto(String s) { return s == null ? "" : s.strip(); }
    public static Config leer(String json) {
        if (json == null || json.isBlank()) return vacio();
        try { return validar(JSON.readValue(json, Config.class)); }
        catch (Exception e) { throw new IllegalStateException("Configuración de variantes inválida", e); }
    }
    public static String escribir(Config c) {
        if (!configurado(c)) return null;
        try { return JSON.writeValueAsString(c); }
        catch (Exception e) { throw new IllegalStateException("No se pudieron guardar las variantes", e); }
    }
    public static Config validar(Config c) {
        if (c == null) return vacio();
        if (c.colores() == null || c.tallas() == null || c.items() == null) throw invalido("Completa la configuración de variantes.");
        if (!configurado(c)) {
            if (!c.colores().isEmpty() || !c.tallas().isEmpty() || !c.items().isEmpty()) throw invalido("Deshabilita y limpia las variantes antes de guardar.");
            return vacio();
        }
        if (c.colores().size() > 12 || c.tallas().size() > 12 || c.items().size() > 48
                || c.usaColores() != !c.colores().isEmpty() || c.usaTallas() != !c.tallas().isEmpty())
            throw invalido("Selecciona entre 1 y 12 opciones por tipo y hasta 48 combinaciones.");
        List<Color> colores = new ArrayList<>(); List<String> tallas = new ArrayList<>();
        Set<String> nombres = new HashSet<>(), nombresTallas = new HashSet<>();
        for (Color color : c.colores()) {
            if (color == null) throw invalido("Color inválido.");
            String n = texto(color.nombre()), hex = texto(color.hex()).toUpperCase(Locale.ROOT);
            if (n.isEmpty() || n.length() > 40 || !hex.matches("#[0-9A-F]{6}") || !nombres.add(n.toLowerCase(Locale.ROOT)))
                throw invalido("Revisa los nombres y códigos de colores; no se admiten nombres repetidos.");
            colores.add(new Color(n, hex));
        }
        for (String talla : c.tallas()) {
            String t = texto(talla);
            if (t.isEmpty() || t.length() > 30 || !nombresTallas.add(t.toLowerCase(Locale.ROOT))) throw invalido("Talla inválida o repetida.");
            tallas.add(t);
        }
        List<String> cs = c.usaColores() ? colores.stream().map(Color::nombre).toList() : List.of("");
        List<String> ts = c.usaTallas() ? tallas : List.of("");
        if (cs.size() * ts.size() > 48 || c.items().size() != cs.size() * ts.size()) throw invalido("Completa todas las combinaciones de color y talla (máximo 48).");
        Map<Clave,Item> mapa = new HashMap<>();
        long total = 0;
        for (Item i : c.items()) {
            if (i == null || i.stock() == null || i.stock() < 0 || !cs.contains(texto(i.color())) || !ts.contains(texto(i.talla()))) throw invalido("Combinación o stock inválido.");
            Clave clave = new Clave(texto(i.color()), texto(i.talla()));
            if (mapa.putIfAbsent(clave, new Item(clave.color(), clave.talla(), i.stock(), i.activo())) != null) throw invalido("Hay combinaciones repetidas.");
            if (i.activo()) total += i.stock();
        }
        if (total > Integer.MAX_VALUE) throw invalido("El stock total supera el máximo permitido.");
        List<Item> items = new ArrayList<>();
        for (String color : cs) for (String talla : ts) items.add(mapa.get(new Clave(color,talla)));
        return new Config(c.usaColores(), c.usaTallas(), List.copyOf(colores), List.copyOf(tallas), List.copyOf(items));
    }
    public static int stockDisponible(Config c) {
        return c.items().stream().filter(Item::activo).mapToInt(Item::stock).sum();
    }
}
