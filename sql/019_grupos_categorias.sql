-- Ejecutar UNA vez en MySQL 8 después de respaldar la base de pruebas.
-- No modifica productos, pedidos ni inventario. Las categorias existentes conservan sus IDs.
USE alma_animal;
ALTER TABLE categorias
    ADD COLUMN grupo VARCHAR(16) NOT NULL DEFAULT 'OTROS',
    ADD COLUMN color VARCHAR(7) NULL,
    ADD COLUMN descripcion VARCHAR(250) NULL,
    ADD CONSTRAINT chk_categoria_grupo CHECK (grupo IN ('FLORAL','ACCESORIOS','OTROS'));

UPDATE categorias SET grupo='FLORAL'
WHERE nombre IN ('Apego y separación','Convivencia y conducta','Tensión y calma','Miedos e inseguridad','Preparados florales','Terapia floral');
UPDATE categorias SET grupo='ACCESORIOS'
WHERE nombre IN ('Accesorios','Camas y descanso','Collares y arneses','Correas','Juguetes','Ropa y vestimenta','Comederos y bebederos','Higiene y cuidado','Transporte y viajes');
UPDATE categorias SET color='#B5A0CE', descripcion='Ausencias, viajes y pérdida de una persona cercana.' WHERE nombre='Apego y separación';
UPDATE categorias SET color='#CA9784', descripcion='Celos y dificultades de convivencia.' WHERE nombre='Convivencia y conducta';
UPDATE categorias SET color='#91B8CC', descripcion='Situaciones de excitación e inquietud.' WHERE nombre='Tensión y calma';
UPDATE categorias SET color='#E2C477', descripcion='Temores a personas, lugares o situaciones.' WHERE nombre='Miedos e inseguridad';

INSERT INTO categorias (nombre, activo, orden, grupo)
SELECT x.nombre, TRUE, x.orden, 'ACCESORIOS' FROM (
    SELECT 'Camas y descanso' AS nombre, 10 AS orden UNION ALL
    SELECT 'Collares y arneses',20 UNION ALL
    SELECT 'Correas',30 UNION ALL
    SELECT 'Juguetes',40 UNION ALL
    SELECT 'Ropa y vestimenta',50 UNION ALL
    SELECT 'Comederos y bebederos',60 UNION ALL
    SELECT 'Higiene y cuidado',70 UNION ALL
    SELECT 'Transporte y viajes',80
) x WHERE NOT EXISTS (SELECT 1 FROM categorias c WHERE c.nombre=x.nombre);

SELECT id,nombre,grupo,orden,activo,color FROM categorias ORDER BY FIELD(grupo,'FLORAL','ACCESORIOS','OTROS'),orden,nombre;
-- Revisar incompatibilidades antiguas, sin convertir ni alterar productos.
SELECT p.id,p.nombre,p.tipo_producto,c.nombre AS categoria,c.grupo
FROM productos p JOIN categorias c ON c.id=p.categoria_id
WHERE (c.grupo='ACCESORIOS' AND p.tipo_producto='FLORAL') OR (c.grupo='FLORAL' AND p.tipo_producto='ACCESORIO');
