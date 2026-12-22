USE alma_animal;

-- Los registros existentes conservan su volumen y reciben el tipo FLORAL.
ALTER TABLE productos
    MODIFY COLUMN contenido_ml INT NULL DEFAULT NULL,
    ADD COLUMN tipo_producto VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'FLORAL',
    ADD COLUMN material VARCHAR(120) NULL,
    ADD COLUMN tamanio VARCHAR(120) NULL,
    ADD COLUMN color VARCHAR(120) NULL,
    ADD CONSTRAINT chk_producto_tipo_volumen CHECK (
        (tipo_producto = 'FLORAL' AND contenido_ml IS NOT NULL AND contenido_ml > 0)
        OR (tipo_producto = 'ACCESORIO' AND contenido_ml IS NULL)
    );

SELECT tipo_producto, COUNT(*) AS cantidad FROM productos GROUP BY tipo_producto;
