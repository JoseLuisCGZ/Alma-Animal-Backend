package com.almaanimal.api.controller;

import com.almaanimal.api.security.CookiesInvitado;
import com.almaanimal.api.service.InvitadoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("local & !prod")
@ConditionalOnProperty(name="app.orders.local-test-enabled", havingValue="true")
@RequestMapping("/api/v1/invitados")
public class InvitadoController {
    public record Correo(@NotBlank @Email @Size(max=100) String correo) {}
    public record Inicio(String desafio) {}
    public record Reenvio(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String desafio) {}
    public record Confirmacion(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String desafio,
                               @NotBlank @Pattern(regexp="[0-9]{6}") String codigo) {}
    private final InvitadoService servicio;
    private final Environment entorno;
    public InvitadoController(InvitadoService servicio, Environment entorno) {this.servicio=servicio;this.entorno=entorno;}
    @PostMapping("/iniciar")
    public ResponseEntity<Inicio> iniciar(@Valid @RequestBody Correo r) {
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(new Inicio(servicio.iniciar(r.correo())));
    }
    @PostMapping("/reenviar")
    public ResponseEntity<Void> reenviar(@Valid @RequestBody Reenvio r) {
        servicio.reenviar(r.desafio());return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
    @PostMapping("/confirmar")
    public ResponseEntity<InvitadoService.Identidad> confirmar(@Valid @RequestBody Confirmacion r) {
        var sesion=servicio.confirmar(r.desafio(),r.codigo());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,CookiesInvitado.crear(entorno,sesion.token()).toString()).body(sesion.identidad());
    }
    @GetMapping("/sesion")
    public ResponseEntity<InvitadoService.Identidad> sesion(HttpServletRequest r) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(servicio.consultar(CookiesInvitado.leer(r,entorno)));
    }
    @PostMapping("/salir")
    public ResponseEntity<Void> salir(HttpServletRequest r) {
        servicio.salir(CookiesInvitado.leer(r,entorno));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE,CookiesInvitado.crear(entorno,null).toString()).build();
    }
}
