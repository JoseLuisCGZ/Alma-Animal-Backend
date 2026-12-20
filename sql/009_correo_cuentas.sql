-- Ejecutar una sola vez, con respaldo y backend detenido. DDL MySQL hace autocommit.
USE alma_animal;
ALTER TABLE usuarios ADD COLUMN correo_verificado BOOLEAN NOT NULL DEFAULT FALSE;
-- La identidad vinculada ya fue comprobada por GoogleTokenService.
UPDATE usuarios SET correo_verificado = TRUE WHERE tipo_usuario = 'Cliente' AND google_sub IS NOT NULL;
-- Clientes tradicionales existentes deben comprobar su correo. No se borra ningún pedido.
CREATE TABLE recuperaciones_cuenta (
    usuario_id BIGINT NOT NULL,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    creado_utc DATETIME(6) NOT NULL,
    expira_utc DATETIME(6) NOT NULL,
    version_sesion BIGINT NOT NULL,
    INDEX ix_recuperaciones_usuario (usuario_id),
    CONSTRAINT fk_recuperacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
) ENGINE=InnoDB;
