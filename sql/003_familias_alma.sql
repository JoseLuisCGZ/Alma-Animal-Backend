USE alma_animal;

INSERT IGNORE INTO categorias (nombre) VALUES
    ('Apego y separación'),
    ('Convivencia y conducta'),
    ('Tensión y calma'),
    ('Miedos e inseguridad');

SELECT id, nombre FROM categorias ORDER BY id;