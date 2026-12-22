USE alma_animal;
CREATE TABLE mfa_equipo (
 usuario_id BIGINT NOT NULL PRIMARY KEY,
 secreto_cifrado VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 recuperaciones VARCHAR(1024) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
 ultimo_paso BIGINT NOT NULL DEFAULT -1,
 fallos INT NOT NULL DEFAULT 0,
 ventana BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT fk_mfa_equipo_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
) ENGINE=InnoDB;
