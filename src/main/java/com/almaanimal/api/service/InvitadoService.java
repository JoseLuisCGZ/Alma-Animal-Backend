package com.almaanimal.api.service;

import com.almaanimal.api.exception.BusinessException;
import com.almaanimal.api.security.CodigoRegistro;
import com.almaanimal.api.security.TokenCorreo;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Profile("local & !prod")
@ConditionalOnProperty(name="app.orders.local-test-enabled", havingValue="true")
public class InvitadoService {
    private final JdbcTemplate db;
    private final CuentaCorreoService correo;
    private final TransactionTemplate tx;
    public record Identidad(Long id, String correo) {}
    public record Sesion(Identidad identidad, String token) {}
    private record Desafio(String correo, String codigoHash, int intentos, int reenvios, boolean vigente, boolean puedeReenviar) {}
    public InvitadoService(JdbcTemplate db, CuentaCorreoService correo, PlatformTransactionManager tm) {
        this.db = db; this.correo = correo; this.tx = new TransactionTemplate(tm);
    }
    public String iniciar(String direccion) {
        String email = CuentaCorreoService.normalizar(direccion);
        correo.validarRegistro(email);
        String desafio = TokenCorreo.generar(), codigo = CodigoRegistro.generar();
        String hash = TokenCorreo.hash(desafio);
        tx.executeWithoutResult(s -> {
            db.update("DELETE FROM invitados_desafios WHERE correo=? AND expira_utc<=UTC_TIMESTAMP(6)", email);
            db.update("""
                INSERT INTO invitados_desafios (correo,desafio_hash,codigo_hash,enviado_utc,expira_utc)
                VALUES (?,?,?,UTC_TIMESTAMP(6),TIMESTAMPADD(MINUTE,10,UTC_TIMESTAMP(6)))
                ON DUPLICATE KEY UPDATE correo=invitados_desafios.correo
                """, email, hash, CodigoRegistro.hash(desafio,codigo));
            if (bloquear(hash) == null) throw new BusinessException("Ya existe una verificación pendiente. Usa el formulario original o espera a que venza.", HttpStatus.TOO_MANY_REQUESTS);
        });
        correo.enviarCodigoInvitado(email,codigo);
        return desafio;
    }
    public void reenviar(String desafio) {
        String hash=TokenCorreo.hash(desafio), codigo=CodigoRegistro.generar();
        String email=tx.execute(s -> {
            Desafio d=vigente(hash);
            correo.validarRegistro(d.correo());
            if (!d.puedeReenviar() || d.reenvios()>=3) throw new BusinessException("Espera dos minutos entre envíos. Máximo tres reenvíos.",HttpStatus.TOO_MANY_REQUESTS);
            db.update("""
                UPDATE invitados_desafios SET codigo_hash=?,intentos=0,reenvios=reenvios+1,
                enviado_utc=UTC_TIMESTAMP(6),expira_utc=TIMESTAMPADD(MINUTE,10,UTC_TIMESTAMP(6)) WHERE desafio_hash=?
                """,CodigoRegistro.hash(desafio,codigo),hash);
            return d.correo();
        });
        correo.enviarCodigoInvitado(email,codigo);
    }
    public Sesion confirmar(String desafio,String codigo) {
        String hash=TokenCorreo.hash(desafio), token=TokenCorreo.generar();
        Identidad identidad=tx.execute(s -> {
            Desafio d=vigente(hash);
            correo.validarRegistro(d.correo());
            if (d.intentos()>=5) return null;
            if (!CodigoRegistro.coincide(desafio,codigo,d.codigoHash())) {
                db.update("UPDATE invitados_desafios SET intentos=intentos+1 WHERE desafio_hash=?",hash);
                return null; // Conservar el intento fallido al confirmar la transacción.
            }
            db.update("""
                INSERT INTO invitados(correo,creado_utc) VALUES (?,UTC_TIMESTAMP(6))
                ON DUPLICATE KEY UPDATE correo=invitados.correo
                """,d.correo());
            Long id=db.queryForObject("SELECT id FROM invitados WHERE correo=? FOR UPDATE",Long.class,d.correo());
            db.update("""
                INSERT INTO invitados_sesiones(invitado_id,token_hash,expira_utc)
                VALUES (?,?,TIMESTAMPADD(HOUR,2,UTC_TIMESTAMP(6)))
                ON DUPLICATE KEY UPDATE token_hash=?,expira_utc=TIMESTAMPADD(HOUR,2,UTC_TIMESTAMP(6))
                """,id,TokenCorreo.hash(token),TokenCorreo.hash(token));
            if (db.update("DELETE FROM invitados_desafios WHERE desafio_hash=?",hash)!=1) throw invalido();
            return new Identidad(id,d.correo());
        });
        if (identidad==null) throw new BusinessException("Código incorrecto o límite de cinco intentos alcanzado.",HttpStatus.BAD_REQUEST);
        return new Sesion(identidad,token);
    }
    public Identidad consultar(String token) {
        if (token==null || !token.matches("[A-Za-z0-9_-]{43}")) throw sinSesion();
        var filas=db.query("""
            SELECT i.id,i.correo FROM invitados i JOIN invitados_sesiones s ON s.invitado_id=i.id
            WHERE s.token_hash=? AND s.expira_utc>UTC_TIMESTAMP(6)
            """,(rs,n)->new Identidad(rs.getLong("id"),rs.getString("correo")),TokenCorreo.hash(token));
        if (filas.size()!=1) throw sinSesion();
        return filas.getFirst();
    }
    // Debe ejecutarse dentro de la transacción del pedido (READ_COMMITTED).
    // Se bloquea primero la identidad y luego la sesión, igual que al confirmar un código.
    public Identidad bloquearSesion(String token) {
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("Se requiere una transacción de pedido");
        Identidad inicial = consultar(token);
        var ids = db.query("SELECT id FROM invitados WHERE id=? FOR UPDATE",
                (rs,n) -> rs.getLong("id"), inicial.id());
        if (ids.size() != 1) throw sinSesion();
        var filas = db.query("""
            SELECT i.id,i.correo FROM invitados i JOIN invitados_sesiones s ON s.invitado_id=i.id
            WHERE i.id=? AND s.token_hash=? AND s.expira_utc>UTC_TIMESTAMP(6) FOR UPDATE
            """, (rs,n) -> new Identidad(rs.getLong("id"),rs.getString("correo")),
                inicial.id(), TokenCorreo.hash(token));
        if (filas.size()!=1) throw sinSesion();
        return filas.getFirst();
    }
    public void salir(String token) {
        if (token!=null && token.matches("[A-Za-z0-9_-]{43}"))
            db.update("DELETE FROM invitados_sesiones WHERE token_hash=?",TokenCorreo.hash(token));
    }
    private Desafio bloquear(String hash) {
        var filas=db.query("""
            SELECT correo,codigo_hash,intentos,reenvios,expira_utc>UTC_TIMESTAMP(6) AS vigente,
            enviado_utc<=TIMESTAMPADD(MINUTE,-2,UTC_TIMESTAMP(6)) AS puede_reenviar
            FROM invitados_desafios WHERE desafio_hash=? FOR UPDATE
            """,(rs,n)->new Desafio(rs.getString("correo"),rs.getString("codigo_hash"),rs.getInt("intentos"),rs.getInt("reenvios"),rs.getBoolean("vigente"),rs.getBoolean("puede_reenviar")),hash);
        return filas.size()==1?filas.getFirst():null;
    }
    private Desafio vigente(String hash) {
        Desafio d=bloquear(hash);
        if (d==null || !d.vigente()) throw invalido();
        return d;
    }
    @Scheduled(initialDelay=60000,fixedDelay=60000)
    public void limpiar() {
        db.update("DELETE FROM invitados_desafios WHERE expira_utc<=UTC_TIMESTAMP(6) LIMIT 500");
        db.update("DELETE FROM invitados_sesiones WHERE expira_utc<=UTC_TIMESTAMP(6) LIMIT 500");
    }
    private static BusinessException invalido() { return new BusinessException("Verificación vencida o no válida. Solicita otro código.",HttpStatus.BAD_REQUEST); }
    private static BusinessException sinSesion() { return new BusinessException("Verifica tu correo para continuar como invitado.",HttpStatus.UNAUTHORIZED); }
}
