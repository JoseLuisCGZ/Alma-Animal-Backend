-- Ejecutar una sola vez después de 021. Respaldar la base antes.
USE alma_animal;
ALTER TABLE pedido_items
    ADD COLUMN variante_id VARCHAR(64) NULL,
    ADD COLUMN variante_color VARCHAR(40) NULL,
    ADD COLUMN variante_talla VARCHAR(30) NULL;
-- Se conserva el bloqueo de publicación de la migración 021.
-- Los detalles anteriores mantienen NULL en estas columnas.
