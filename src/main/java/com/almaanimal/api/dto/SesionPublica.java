package com.almaanimal.api.dto;

/** La respuesta HTTP nunca incluye el JWT. expiraEn se expresa en milisegundos Unix. */
public record SesionPublica(UsuarioResponse usuario, long expiraEn) {}
