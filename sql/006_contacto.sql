USE alma_animal;
CREATE TABLE IF NOT EXISTS consultas_contacto (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  nombre VARCHAR(100) NOT NULL,
  correo VARCHAR(100) NOT NULL,
  comentario VARCHAR(500) NOT NULL,
  creado_utc DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_contacto_fecha (creado_utc)
);
SHOW TABLES LIKE 'consultas_contacto';
