-- Ejecutar una sola vez, con respaldo previo y backend detenido, después de 017.
USE alma_animal;
ALTER TABLE pedidos
    ADD COLUMN invitado_id BIGINT NULL,
    ADD CONSTRAINT fk_pedidos_invitado FOREIGN KEY (invitado_id) REFERENCES invitados(id) ON DELETE RESTRICT,
    ADD UNIQUE KEY uq_pedidos_invitado_solicitud (invitado_id, solicitud_id),
    ADD INDEX ix_pedidos_invitado_estado (invitado_id, estado);
-- Los pedidos históricos se conservan sin cambios; usuario_id puede ser NULL.
