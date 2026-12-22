package com.almaanimal.api.auditoria;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AuditoriaRegistro {
    private final JdbcTemplate db;
    public AuditoriaRegistro(JdbcTemplate db) { this.db=db; }
    public void registrar(AuditoriaContexto.Actor actor, AuditoriaAccion accion, int http) {
        String resultado=http>=200&&http<300?"EXITOSO":http>=500?"ERROR":"RECHAZADO";
        db.update("INSERT INTO auditoria_eventos(fecha_utc,actor_id,actor_rol,accion,recurso,recurso_id,resultado,estado_http,detalle) VALUES(UTC_TIMESTAMP(6),?,?,?,?,?,?,?,NULL)",
            actor.id(),actor.rol(),accion.name(),"CUENTA",Long.toString(actor.id()),resultado,http);
    }
}
