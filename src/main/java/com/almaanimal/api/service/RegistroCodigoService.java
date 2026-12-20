package com.almaanimal.api.service;

import com.almaanimal.api.dto.RegistroRequest;
import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.model.Rol;
import com.almaanimal.api.model.Usuario;
import com.almaanimal.api.repository.UsuarioRepository;
import com.almaanimal.api.security.CodigoRegistro;
import com.almaanimal.api.security.TokenCorreo;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@EnableScheduling
public class RegistroCodigoService {
    private final JdbcTemplate db;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final CuentaCorreoService correo;
    private final TransactionTemplate tx;
    private record Pendiente(String correo, String nombre, String apellidos, String claveHash,
                             String codigoHash, int intentos, int reenvios, boolean vigente, boolean puedeReenviar) {}

    public RegistroCodigoService(JdbcTemplate db, UsuarioRepository usuarios, PasswordEncoder encoder,
                                 CuentaCorreoService correo, PlatformTransactionManager tm) {
        this.db=db; this.usuarios=usuarios; this.encoder=encoder; this.correo=correo; this.tx=new TransactionTemplate(tm);
    }

    public String iniciar(RegistroRequest r) {
        String direccion=CuentaCorreoService.normalizar(r.correo());
        correo.validarRegistro(direccion);
        if (r.contrasena().isBlank() || r.contrasena().length()<12 || r.contrasena().length()>64
                || r.contrasena().getBytes(StandardCharsets.UTF_8).length>72)
            throw new BusinessException("Usa entre 12 y 64 caracteres y como máximo 72 bytes",HttpStatus.BAD_REQUEST);
        if (usuarios.existsByCorreoIgnoreCase(direccion)) throw existente();
        String desafio=TokenCorreo.generar(), codigo=CodigoRegistro.generar();
        String claveHash=encoder.encode(r.contrasena());
        String desafioHash=TokenCorreo.hash(desafio), codigoHash=CodigoRegistro.hash(desafio,codigo);
        tx.executeWithoutResult(status -> {
            // La PK por correo serializa los registros simultáneos. Un tercero no reemplaza un desafío vigente.
            db.update("DELETE FROM registros_pendientes WHERE correo=? AND expira_utc<=UTC_TIMESTAMP(6)",direccion);
            // No usar INSERT IGNORE: no ocultar errores de datos ajenos al conflicto de unicidad.
            db.update("""
                INSERT INTO registros_pendientes (correo,desafio_hash,codigo_hash,nombre,apellidos,contrasena_hash,creado_utc,enviado_utc,expira_utc)
                VALUES (?,?,?,?,?,?,UTC_TIMESTAMP(6),UTC_TIMESTAMP(6),TIMESTAMPADD(MINUTE,10,UTC_TIMESTAMP(6)))
                ON DUPLICATE KEY UPDATE correo=registros_pendientes.correo
                """,direccion,desafioHash,codigoHash,r.nombre().trim(),r.apellidos().trim(),claveHash);
            if (bloquear(desafioHash).isEmpty()) throw new BusinessException("Ya hay un registro pendiente. Usa el formulario original o espera a que venza.",HttpStatus.TOO_MANY_REQUESTS);
            if (usuarios.existsByCorreoIgnoreCase(direccion)) throw existente();
        });
        correo.enviarCodigoRegistro(direccion,codigo);
        return desafio;
    }

    public void reenviar(String desafio) {
        String hash=TokenCorreo.hash(desafio), codigo=CodigoRegistro.generar();
        String destino=tx.execute(status -> {
            Pendiente p=pendiente(hash);
            correo.validarRegistro(p.correo());
            if (usuarios.existsByCorreoIgnoreCase(p.correo())) throw existente();
            if (!p.puedeReenviar() || p.reenvios()>=3) throw new BusinessException("Espera dos minutos entre envíos. Máximo tres reenvíos por registro.",HttpStatus.TOO_MANY_REQUESTS);
            db.update("""
                UPDATE registros_pendientes SET codigo_hash=?, intentos=0, reenvios=reenvios+1,
                enviado_utc=UTC_TIMESTAMP(6), expira_utc=TIMESTAMPADD(MINUTE,10,UTC_TIMESTAMP(6)) WHERE desafio_hash=?
                """,CodigoRegistro.hash(desafio,codigo),hash);
            return p.correo();
        });
        correo.enviarCodigoRegistro(destino,codigo);
    }

    public void confirmar(String desafio,String codigo) {
        String hash=TokenCorreo.hash(desafio);
        boolean correcto=Boolean.TRUE.equals(tx.execute(status -> {
            Pendiente p=pendiente(hash);
            correo.validarRegistro(p.correo());
            if (p.intentos()>=5) return false;
            if (!CodigoRegistro.coincide(desafio,codigo,p.codigoHash())) {
                // No lanzar excepción dentro de la transacción: el intento fallido debe persistir.
                db.update("UPDATE registros_pendientes SET intentos=intentos+1 WHERE desafio_hash=?",hash);
                return false;
            }
            if (usuarios.existsByCorreoIgnoreCase(p.correo())) throw existente();
            Usuario u=new Usuario(); u.setRol(Rol.CLIENTE); u.setCorreo(p.correo());
            u.setNombre(p.nombre()); u.setApellidos(p.apellidos()); u.setContrasenaHash(p.claveHash()); u.marcarCorreoVerificado();
            // La restricción UNIQUE de usuarios.correo es la última barrera frente al registro Google concurrente.
            usuarios.saveAndFlush(u);
            if (db.update("DELETE FROM registros_pendientes WHERE desafio_hash=?",hash)!=1)
                throw invalido();
            return true;
        }));
        if (!correcto) throw new BusinessException("Código incorrecto o límite de cinco intentos alcanzado. Solicita otro código si corresponde.",HttpStatus.BAD_REQUEST);
    }

    private Pendiente pendiente(String hash) {
        var filas=bloquear(hash);
        if (filas.size()!=1 || !filas.getFirst().vigente()) throw invalido();
        return filas.getFirst();
    }
    private List<Pendiente> bloquear(String hash) {
        return db.query("""
            SELECT correo,nombre,apellidos,contrasena_hash,codigo_hash,intentos,reenvios,
            expira_utc>UTC_TIMESTAMP(6) AS vigente,
            enviado_utc<=TIMESTAMPADD(MINUTE,-2,UTC_TIMESTAMP(6)) AS puede_reenviar
            FROM registros_pendientes WHERE desafio_hash=? FOR UPDATE
            """,(rs,n)->new Pendiente(rs.getString("correo"),rs.getString("nombre"),rs.getString("apellidos"),
                rs.getString("contrasena_hash"),rs.getString("codigo_hash"),rs.getInt("intentos"),rs.getInt("reenvios"),
                rs.getBoolean("vigente"),rs.getBoolean("puede_reenviar")),hash);
    }
    @Scheduled(initialDelay=60000,fixedDelay=60000)
    public void limpiar() { db.update("DELETE FROM registros_pendientes WHERE expira_utc<=UTC_TIMESTAMP(6) LIMIT 500"); }
    private static BusinessException invalido() {return new BusinessException("Registro vencido o no válido. Inicia otro registro.",HttpStatus.BAD_REQUEST);}
    private static BusinessException existente() {return new BusinessException("Ya existe una cuenta con este correo. Inicia sesión o solicita recuperación.",HttpStatus.CONFLICT);}
}
