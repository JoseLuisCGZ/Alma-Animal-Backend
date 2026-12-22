package com.almaanimal.api.service;

import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.MfaCrypto;
import java.time.Instant;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaEquipoService {
    public enum Resultado { OK, REQUERIDO, NO_CONFIGURADO, INVALIDO, LIMITE, NO_DISPONIBLE }
    private record Estado(String secreto,String recuperacion,long ultimo,int fallos,long ventana) {}
    private final JdbcTemplate db;
    private final UsuarioRepository usuarios;
    private final String clave;
    public MfaEquipoService(JdbcTemplate db,UsuarioRepository usuarios,@Value("${app.auth.mfa.key:}") String clave) {
        this.db=db;this.usuarios=usuarios;this.clave=clave;
    }
    // Devuelve resultado en lugar de lanzar excepcion por codigo incorrecto: el contador debe quedar confirmado.
    @Transactional
    public Resultado verificar(Usuario previo,String codigo) {
        Usuario u=usuarios.buscarParaAdministrar(previo.getId()).orElse(null);
        if(u==null||u.isBloqueado()||u.getRol()==Rol.CLIENTE||u.getRol()!=previo.getRol()
                ||u.getVersionSesion()!=previo.getVersionSesion()||!Objects.equals(u.getContrasenaHash(),previo.getContrasenaHash()))return Resultado.INVALIDO;
        byte[] k;
        try{k=MfaCrypto.clave(clave);}catch(IllegalArgumentException ex){return Resultado.NO_DISPONIBLE;}
        try {
            var filas=db.query("SELECT secreto_cifrado,recuperaciones,ultimo_paso,fallos,ventana FROM mfa_equipo WHERE usuario_id=? FOR UPDATE",
                (r,i)->new Estado(r.getString(1),r.getString(2),r.getLong(3),r.getInt(4),r.getLong(5)),u.getId());
            if(filas.isEmpty())return Resultado.NO_CONFIGURADO;
            Estado e=filas.getFirst();
            if(codigo==null||codigo.isBlank())return Resultado.REQUERIDO;
            long ahora=Instant.now().getEpochSecond();
            long ventana=e.ventana(); int fallos=e.fallos();
            if(ventana<=0||ahora-ventana>=300){ventana=ahora;fallos=0;}
            if(fallos>=5)return Resultado.LIMITE;
            long paso=e.ultimo(); boolean correcto=false;
            var recuperaciones=new ArrayList<>(Arrays.asList(e.recuperacion().split(",")));
            if(codigo.matches("[0-9]{6}")){
                byte[] secreto=MfaCrypto.descifrar(e.secreto(),k,u.getId());
                try {long p=MfaCrypto.pasoValido(secreto,codigo,ahora/30,paso);if(p>=0){paso=p;correcto=true;}}
                finally{Arrays.fill(secreto,(byte)0);}
            }else if(codigo.matches("[0-9a-fA-F]{32}")){
                String hash=MfaCrypto.hashRecuperacion(codigo.toLowerCase(java.util.Locale.ROOT),u.getId());
                for(int i=0;i<recuperaciones.size();i++)if(MessageDigest.isEqual(hash.getBytes(StandardCharsets.US_ASCII),recuperaciones.get(i).getBytes(StandardCharsets.US_ASCII))){recuperaciones.remove(i);correcto=true;break;}
            }
            if(!correcto){db.update("UPDATE mfa_equipo SET fallos=?,ventana=? WHERE usuario_id=?",fallos+1,ventana,u.getId());return Resultado.INVALIDO;}
            db.update("UPDATE mfa_equipo SET ultimo_paso=?,recuperaciones=?,fallos=0,ventana=0 WHERE usuario_id=?",paso,String.join(",",recuperaciones),u.getId());
            return Resultado.OK;
        }catch(GeneralSecurityException|IllegalArgumentException ex){return Resultado.NO_DISPONIBLE;}
        finally{Arrays.fill(k,(byte)0);}
    }
}
