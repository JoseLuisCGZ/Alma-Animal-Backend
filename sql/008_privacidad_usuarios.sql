-- Ejecutar una sola vez sobre la base de desarrollo, después de respaldarla.
-- En una base nueva ejecutar después de 000 a 007, antes de iniciar Spring Boot.
-- No borra usuarios, pedidos ni datos históricos.
ALTER TABLE usuarios
    MODIFY COLUMN run VARCHAR(9) NULL,
    ADD COLUMN bloqueado BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN version_sesion BIGINT NOT NULL DEFAULT 0;
