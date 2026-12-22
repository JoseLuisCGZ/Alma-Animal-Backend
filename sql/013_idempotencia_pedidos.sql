-- Ejecutar una sola vez, con el backend detenido y un respaldo previo.
USE alma_animal;
ALTER TABLE pedidos
    ADD COLUMN solicitud_id VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN solicitud_huella VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD UNIQUE KEY uq_pedidos_usuario_solicitud (usuario_id, solicitud_id);
-- Las filas anteriores conservan NULL en ambas columnas y no se modifican.
