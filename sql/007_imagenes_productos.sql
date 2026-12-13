USE alma_animal;

-- Migración aditiva: conserva los productos, pedidos y rutas de imágenes anteriores.
CREATE TABLE IF NOT EXISTS producto_imagenes (
    id CHAR(36) PRIMARY KEY,
    producto_id VARCHAR(100) NOT NULL,
    posicion SMALLINT NOT NULL,
    ruta VARCHAR(255) NOT NULL,
    contenido MEDIUMBLOB NULL,
    UNIQUE KEY uk_producto_imagen_posicion (producto_id, posicion),
    CONSTRAINT fk_imagen_producto FOREIGN KEY (producto_id)
        REFERENCES productos(id) ON UPDATE CASCADE ON DELETE CASCADE
);
