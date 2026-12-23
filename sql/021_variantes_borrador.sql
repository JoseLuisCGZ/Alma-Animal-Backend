-- Ejecutar UNA vez después de la migración 020 y un respaldo.
USE alma_animal;
ALTER TABLE productos ADD COLUMN variantes_borrador TEXT NULL,
  ADD CONSTRAINT chk_producto_variantes_borrador CHECK (
    variantes_borrador IS NULL OR (JSON_VALID(variantes_borrador) AND activo = FALSE));
-- No modifica productos, stock ni pedidos existentes.
