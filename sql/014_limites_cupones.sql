-- Ejecutar una sola vez, con el backend detenido y respaldo verificado.
USE alma_animal;
ALTER TABLE descuentos
    ADD COLUMN limite_total INT NULL,
    ADD COLUMN limite_cliente INT NULL,
    ADD COLUMN compra_minima DECIMAL(12,2) NULL,
    ADD CONSTRAINT chk_descuento_limite_total CHECK (limite_total IS NULL OR limite_total BETWEEN 1 AND 1000000),
    ADD CONSTRAINT chk_descuento_limite_cliente CHECK (limite_cliente IS NULL OR limite_cliente BETWEEN 1 AND 1000000),
    ADD CONSTRAINT chk_descuento_limites CHECK (limite_total IS NULL OR limite_cliente IS NULL OR limite_cliente <= limite_total),
    ADD CONSTRAINT chk_descuento_minimo CHECK (compra_minima IS NULL OR (compra_minima >= 0 AND compra_minima = FLOOR(compra_minima)));
ALTER TABLE pedidos ADD INDEX ix_pedidos_cupon_estado_usuario (cupon, estado, usuario_id);
