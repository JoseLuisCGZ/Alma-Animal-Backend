-- Alma Animal: aceptación de condiciones de compra; no habilita ventas reales.
USE alma_animal;
ALTER TABLE pedidos
    ADD COLUMN version_condiciones VARCHAR(40) NULL,
    ADD COLUMN condiciones_aceptadas_utc DATETIME(6) NULL,
    ADD CONSTRAINT chk_pedido_condiciones_pareadas CHECK (
        (version_condiciones IS NULL AND condiciones_aceptadas_utc IS NULL)
        OR (version_condiciones IS NOT NULL AND condiciones_aceptadas_utc IS NOT NULL)
    );
-- Los pedidos anteriores se conservan sin aceptación inventada.
