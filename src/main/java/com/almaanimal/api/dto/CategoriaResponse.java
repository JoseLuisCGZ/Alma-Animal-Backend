package com.almaanimal.api.dto;

import com.almaanimal.api.model.Categoria;

public record CategoriaResponse(Long id, String nombre, boolean activo, Integer orden,
                                String grupo, String color, String descripcion) {

    public CategoriaResponse(Long id, String nombre, boolean activo, Integer orden) {
        this(id, nombre, activo, orden, "OTROS", null, null);
    }

    public CategoriaResponse(Long id, String nombre) {
        this(id, nombre, true, 0);
    }

    public static CategoriaResponse from(Categoria c) {
        return new CategoriaResponse(c.getId(), c.getNombre(), c.isActivo(), c.getOrden(), c.getGrupo(), c.getColor(), c.getDescripcion());
    }
}
