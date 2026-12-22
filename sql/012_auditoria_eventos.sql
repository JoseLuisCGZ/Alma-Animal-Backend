USE alma_animal;
CREATE TABLE auditoria_eventos (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    fecha_utc DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    actor_id BIGINT NOT NULL,
    actor_rol VARCHAR(20) CHARACTER SET ascii NOT NULL,
    accion VARCHAR(40) CHARACTER SET ascii NOT NULL,
    recurso VARCHAR(20) CHARACTER SET ascii NOT NULL,
    recurso_id VARCHAR(120) CHARACTER SET ascii NULL,
    resultado VARCHAR(16) CHARACTER SET ascii NOT NULL,
    estado_http SMALLINT NOT NULL,
    detalle VARCHAR(255) NULL,
    INDEX ix_auditoria_fecha (fecha_utc, id),
    INDEX ix_auditoria_accion (accion, id),
    INDEX ix_auditoria_actor (actor_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- Sin FK al actor: conservar trazabilidad aunque la cuenta se elimine en el futuro.
