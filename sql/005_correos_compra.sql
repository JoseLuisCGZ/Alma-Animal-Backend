USE alma_animal;

CREATE TABLE IF NOT EXISTS correos_compra (
    pedido_id BIGINT PRIMARY KEY,
    estado VARCHAR(20) NOT NULL,
    creado_utc DATETIME NOT NULL,
    actualizado_utc DATETIME NOT NULL,
    enviado_utc DATETIME NULL,
    CONSTRAINT fk_correo_compra_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id) ON DELETE RESTRICT,
    CONSTRAINT chk_correo_compra_estado CHECK (estado IN ('enviando', 'enviado', 'revision'))
);

SELECT COALESCE(MAX(id), 0) AS ultimo_pedido FROM pedidos;
