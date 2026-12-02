CREATE DATABASE IF NOT EXISTS alma_animal
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE alma_animal;

CREATE TABLE IF NOT EXISTS categorias (
                                          id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                          nombre VARCHAR(50) NOT NULL UNIQUE
    );


CREATE TABLE IF NOT EXISTS productos (
                                         id VARCHAR(100) PRIMARY KEY,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(500),
    proposito TEXT,
    ingredientes TEXT,
    modo_uso TEXT,
    advertencia TEXT,
    contenido_ml INT NOT NULL DEFAULT 30,
    precio DECIMAL(12,2) NOT NULL DEFAULT 0,
    precio_anterior DECIMAL(12,2),
    descuento VARCHAR(20),
    stock INT NOT NULL DEFAULT 0,
    stock_critico INT DEFAULT 3,
    categoria_id BIGINT NOT NULL,
    imagen VARCHAR(255),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    destacado BOOLEAN NOT NULL DEFAULT FALSE,

    CONSTRAINT fk_producto_categoria
    FOREIGN KEY (categoria_id)
    REFERENCES categorias(id)
    ON UPDATE CASCADE
    ON DELETE RESTRICT,

    CONSTRAINT chk_producto_precio
    CHECK (precio >= 0),

    CONSTRAINT chk_producto_stock
    CHECK (stock >= 0),

    CONSTRAINT chk_producto_contenido
    CHECK (contenido_ml > 0)
    );


CREATE TABLE IF NOT EXISTS usuarios (
                                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                        run VARCHAR(9) NOT NULL UNIQUE,
    nombre VARCHAR(50) NOT NULL,
    apellidos VARCHAR(100) NOT NULL,
    correo VARCHAR(100) NOT NULL UNIQUE,
    contrasena_hash VARCHAR(255) NOT NULL,
    google_sub VARCHAR(255),
    telefono VARCHAR(20),
    fecha_nacimiento DATE,

    tipo_usuario ENUM(
                         'Administrador',
                         'Vendedor',
                         'Cliente'
                     ) NOT NULL DEFAULT 'Cliente',

    region VARCHAR(100),
    comuna VARCHAR(100),
    direccion VARCHAR(300),
    fecha_registro TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    UNIQUE KEY uk_usuarios_google_sub (google_sub)
    );

CREATE TABLE IF NOT EXISTS pedidos (
                                       id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                       usuario_id BIGINT,
                                       cliente_nombre VARCHAR(150),
    cliente_correo VARCHAR(100),
    cliente_telefono VARCHAR(20),
    envio_region VARCHAR(100),
    envio_comuna VARCHAR(100),
    envio_direccion VARCHAR(300),
    cupon VARCHAR(30),
    subtotal DECIMAL(12,2) NOT NULL DEFAULT 0,
    descuento DECIMAL(12,2) NOT NULL DEFAULT 0,
    costo_envio DECIMAL(12,2) NOT NULL DEFAULT 0,
    total DECIMAL(12,2) NOT NULL DEFAULT 0,
    estado VARCHAR(30) NOT NULL DEFAULT 'Pendiente de pago',
    codigo_seguimiento VARCHAR(100),
    fecha_expiracion DATETIME,
    fecha TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_pedido_usuario
    FOREIGN KEY (usuario_id)
    REFERENCES usuarios(id)
    ON UPDATE CASCADE
    ON DELETE SET NULL
    );


CREATE TABLE IF NOT EXISTS pedido_items (
                                            id BIGINT AUTO_INCREMENT PRIMARY KEY,
                                            pedido_id BIGINT NOT NULL,
                                            producto_id VARCHAR(100) NOT NULL,
    cantidad INT NOT NULL,
    precio_unitario DECIMAL(12,2) NOT NULL,

    CONSTRAINT fk_item_pedido
    FOREIGN KEY (pedido_id)
    REFERENCES pedidos(id)
    ON UPDATE CASCADE
    ON DELETE CASCADE,

    CONSTRAINT fk_item_producto
    FOREIGN KEY (producto_id)
    REFERENCES productos(id)
    ON UPDATE CASCADE
    ON DELETE RESTRICT,

    CONSTRAINT chk_item_cantidad
    CHECK (cantidad > 0)
    );


INSERT IGNORE INTO categorias (nombre)
VALUES
    ('Terapia floral'),
    ('Preparados florales'),
    ('Otros productos');


SELECT DATABASE() AS base_activa;

SHOW TABLES;

SELECT * FROM categorias;