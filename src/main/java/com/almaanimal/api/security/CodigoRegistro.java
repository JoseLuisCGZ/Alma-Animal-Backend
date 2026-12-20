package com.almaanimal.api.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;

public final class CodigoRegistro {
    private static final SecureRandom RANDOM = new SecureRandom();
    private CodigoRegistro() {}
    public static String generar() { return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000)); }
    public static String hash(String desafio, String codigo) {
        // La clave aleatoria original del navegador no se almacena en MySQL.
        TokenCorreo.hash(desafio);
        if (codigo == null || !codigo.matches("[0-9]{6}")) throw new IllegalArgumentException("Código no válido");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(("registro:" + desafio + ":" + codigo).getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    public static boolean coincide(String desafio, String codigo, String esperado) {
        return MessageDigest.isEqual(hash(desafio,codigo).getBytes(StandardCharsets.US_ASCII), esperado.getBytes(StandardCharsets.US_ASCII));
    }
}
