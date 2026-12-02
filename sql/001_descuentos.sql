-- Alma Animal: cupones administrables. Ejecutar como administrador MySQL.
USE alma_animal;
CREATE TABLE IF NOT EXISTS descuentos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo VARCHAR(20) NOT NULL UNIQUE,
    porcentaje INT NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    fecha_inicio DATETIME NULL,
    fecha_fin DATETIME NULL,
    CONSTRAINT chk_descuento_porcentaje CHECK (porcentaje BETWEEN 1 AND 99),
    CONSTRAINT chk_descuento_fechas CHECK (fecha_inicio IS NULL OR fecha_fin IS NULL OR fecha_fin > fecha_inicio)
);
SHOW TABLES;
