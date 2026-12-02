-- Alma Animal: tarifas por region. No contiene precios comerciales.
USE alma_animal;
CREATE TABLE IF NOT EXISTS tarifas_envio (
    region_codigo VARCHAR(40) PRIMARY KEY,
    region_nombre VARCHAR(100) NOT NULL,
    costo DECIMAL(12,2) NULL,
    activo BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT chk_tarifa_costo CHECK (costo IS NULL OR (costo >= 0 AND costo = FLOOR(costo))),
    CONSTRAINT chk_tarifa_activa CHECK (activo = FALSE OR costo IS NOT NULL)
);
INSERT IGNORE INTO tarifas_envio (region_codigo, region_nombre) VALUES
    ('arica-parinacota', 'Arica y Parinacota'),
    ('tarapaca', 'Tarapacá'),
    ('antofagasta', 'Antofagasta'),
    ('atacama', 'Atacama'),
    ('coquimbo', 'Coquimbo'),
    ('valparaiso', 'Valparaíso'),
    ('metropolitana', 'Región Metropolitana de Santiago'),
    ('ohiggins', 'O’Higgins'),
    ('maule', 'Maule'),
    ('nuble', 'Ñuble'),
    ('biobio', 'Biobío'),
    ('araucania', 'La Araucanía'),
    ('los-rios', 'Los Ríos'),
    ('los-lagos', 'Los Lagos'),
    ('aysen', 'Aysén'),
    ('magallanes', 'Magallanes y de la Antártica Chilena');
SELECT * FROM tarifas_envio ORDER BY region_nombre;
