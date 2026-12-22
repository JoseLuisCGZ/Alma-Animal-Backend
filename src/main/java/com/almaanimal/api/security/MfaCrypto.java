package com.almaanimal.api.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** RFC 6238: HMAC-SHA1, seis digitos, periodo de 30 segundos. */
public final class MfaCrypto {
    private static final SecureRandom RNG = new SecureRandom();
    private static final String ABC = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private MfaCrypto() {}
    public static byte[] azar(int n) { byte[] b = new byte[n]; RNG.nextBytes(b); return b; }
    public static byte[] clave(String b64) {
        byte[] k = Base64.getDecoder().decode(b64);
        if (k.length != 32) throw new IllegalArgumentException("Clave MFA invalida");
        return k;
    }
    public static String base32(byte[] datos) {
        StringBuilder s = new StringBuilder(); int buffer=0, bits=0;
        for (byte b: datos) { buffer=(buffer<<8)|(b&255); bits+=8;
            while(bits>=5) {bits-=5;s.append(ABC.charAt((buffer>>>bits)&31));}
        }
        if(bits>0)s.append(ABC.charAt((buffer<<(5-bits))&31));
        return s.toString();
    }
    public static String cifrar(byte[] secreto, byte[] clave, long uid) throws GeneralSecurityException {
        byte[] iv=azar(12); Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(clave,"AES"),new GCMParameterSpec(128,iv));
        c.updateAAD(ByteBuffer.allocate(8).putLong(uid).array());
        byte[] cifrado=c.doFinal(secreto);
        return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length+cifrado.length).put(iv).put(cifrado).array());
    }
    public static byte[] descifrar(String dato, byte[] clave,long uid) throws GeneralSecurityException {
        byte[] b=Base64.getDecoder().decode(dato);
        if(b.length!=48)throw new GeneralSecurityException("Secreto MFA invalido");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,new SecretKeySpec(clave,"AES"),new GCMParameterSpec(128,b,0,12));
        c.updateAAD(ByteBuffer.allocate(8).putLong(uid).array());
        return c.doFinal(b,12,b.length-12);
    }
    public static String totp(byte[] secreto,long paso) throws GeneralSecurityException {
        Mac m=Mac.getInstance("HmacSHA1");m.init(new SecretKeySpec(secreto,"HmacSHA1"));
        byte[] h=m.doFinal(ByteBuffer.allocate(8).putLong(paso).array()); int o=h[h.length-1]&15;
        int v=((h[o]&127)<<24)|((h[o+1]&255)<<16)|((h[o+2]&255)<<8)|(h[o+3]&255);
        return String.format(java.util.Locale.ROOT,"%06d",v%1000000);
    }
    public static long pasoValido(byte[] secreto,String codigo,long actual,long ultimo) throws GeneralSecurityException {
        if(codigo==null||!codigo.matches("[0-9]{6}"))return -1;
        long valido=-1;
        for(long p=actual-1;p<=actual+1;p++) {
            boolean igual=MessageDigest.isEqual(totp(secreto,p).getBytes(StandardCharsets.US_ASCII),codigo.getBytes(StandardCharsets.US_ASCII));
            if(igual&&p>ultimo)valido=p;
        }
        return valido;
    }
    public static String hashRecuperacion(String codigo,long uid) throws GeneralSecurityException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(("alma-mfa:"+uid+":"+codigo).getBytes(StandardCharsets.US_ASCII)));
    }
}
