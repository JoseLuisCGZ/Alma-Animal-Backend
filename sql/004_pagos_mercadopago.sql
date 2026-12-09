USE alma_animal;

CREATE TABLE IF NOT EXISTS pagos_pedido (
    pedido_id BIGINT PRIMARY KEY,
    referencia VARCHAR(64) NOT NULL UNIQUE,
    idempotencia VARCHAR(36) NOT NULL UNIQUE,
    orden_mp VARCHAR(90) UNIQUE,
    total DECIMAL(12,2) NOT NULL,
    pagado DECIMAL(12,2),
    moneda CHAR(3) NOT NULL DEFAULT 'CLP',
    estado VARCHAR(40) NOT NULL,
    detalle_estado VARCHAR(100),
    checkout_url VARCHAR(2048),
    creado_utc DATETIME NOT NULL,
    actualizado_utc DATETIME NOT NULL,
    CONSTRAINT fk_pago_pedido FOREIGN KEY (pedido_id) REFERENCES pedidos(id) ON DELETE RESTRICT,
    CONSTRAINT chk_pago_total CHECK (total > 0),
    CONSTRAINT chk_pago_pagado CHECK (pagado IS NULL OR (pagado >= 0 AND pagado <= total))
);

SHOW TABLES LIKE 'pagos_pedido';
