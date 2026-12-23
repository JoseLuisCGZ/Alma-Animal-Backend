-- Ejecutar una sola vez, con respaldo previo y backend detenido.
USE alma_animal;
CREATE TABLE invitados (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    correo VARCHAR(100) NOT NULL UNIQUE,
    creado_utc DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE invitados_desafios (
    correo VARCHAR(100) NOT NULL PRIMARY KEY,
    desafio_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    codigo_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    enviado_utc DATETIME(6) NOT NULL,
    expira_utc DATETIME(6) NOT NULL,
    intentos INT NOT NULL DEFAULT 0,
    reenvios INT NOT NULL DEFAULT 0,
    INDEX ix_invitados_desafios_expira (expira_utc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE invitados_sesiones (
    invitado_id BIGINT NOT NULL PRIMARY KEY,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    expira_utc DATETIME(6) NOT NULL,
    INDEX ix_invitados_sesiones_expira (expira_utc),
    CONSTRAINT fk_invitados_sesiones FOREIGN KEY (invitado_id) REFERENCES invitados(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
