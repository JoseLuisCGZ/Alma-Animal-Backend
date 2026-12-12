package com.almaanimal.api.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/contacto")
@Profile("local & !prod")
@Tag(name = "Contacto - bandeja interna")
public class ContactoController {
    private final JdbcTemplate jdbc;
    public ContactoController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @PostMapping
    public ResponseEntity<Map<String, String>> recibir(@Valid @RequestBody Consulta consulta) {
        jdbc.update("INSERT INTO consultas_contacto (nombre, correo, comentario, creado_utc) VALUES (?, ?, ?, UTC_TIMESTAMP())",
                consulta.nombre().strip(), consulta.correo().strip(), consulta.comentario().strip());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(Map.of("mensaje", "Tu consulta fue recibida por Alma Animal."));
    }

    @GetMapping
    public ResponseEntity<List<Mensaje>> listar() {
        // SecurityConfig limita este endpoint al administrador.
        var mensajes = jdbc.query("SELECT id, nombre, correo, comentario, creado_utc FROM consultas_contacto ORDER BY id DESC LIMIT 100",
                (rs, fila) -> new Mensaje(rs.getLong("id"), rs.getString("nombre"), rs.getString("correo"),
                        rs.getString("comentario"), rs.getObject("creado_utc", LocalDateTime.class)));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(mensajes);
    }

    public record Consulta(
            @NotBlank @Size(max = 100) String nombre,
            @NotBlank @Email @Size(max = 100)
            @Pattern(regexp = "(?i)^[^@\\s]+@(gmail[.]com|duoc[.]cl|profesor[.]duoc[.]cl)$", message = "Usa un correo Gmail o Duoc permitido") String correo,
            @NotBlank @Size(max = 500) String comentario) {}
    public record Mensaje(Long id, String nombre, String correo, String comentario, LocalDateTime creadoUtc) {}
}
