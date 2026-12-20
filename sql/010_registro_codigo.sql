-- Ejecutar una sola vez con respaldo previo y backend detenido.
USE alma_animal;
CREATE TABLE registros_pendientes (
    correo VARCHAR(100) NOT NULL PRIMARY KEY,
    desafio_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    codigo_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    contrasena_hash VARCHAR(255) NOT NULL,
    creado_utc DATETIME(6) NOT NULL,
    enviado_utc DATETIME(6) NOT NULL,
    expira_utc DATETIME(6) NOT NULL,
    intentos INT NOT NULL DEFAULT 0,
    reenvios INT NOT NULL DEFAULT 0,
    INDEX ix_registros_expira (expira_utc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
