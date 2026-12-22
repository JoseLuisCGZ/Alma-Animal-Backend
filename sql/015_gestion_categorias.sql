-- Alma Animal: gestion de categorias. Ejecutar una sola vez tras respaldo.
USE alma_animal;
ALTER TABLE categorias
    ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN orden INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_categoria_orden CHECK (orden BETWEEN 0 AND 9999);
