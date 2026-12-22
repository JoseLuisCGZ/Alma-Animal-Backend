package com.almaanimal.api.controller;

import com.almaanimal.api.dto.CambioClavePerfilRequest;
import com.almaanimal.api.dto.PerfilRequest;
import com.almaanimal.api.dto.EliminarCuentaRequest;
import com.almaanimal.api.dto.UsuarioResponse;
import com.almaanimal.api.security.CookiesSesion;
import com.almaanimal.api.service.PerfilService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.core.env.Environment;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/perfil")
public class PerfilController {
    private final PerfilService perfil;
    private final Environment entorno;
    public PerfilController(PerfilService perfil, Environment entorno) { this.perfil = perfil; this.entorno = entorno; }

    @PutMapping
    public ResponseEntity<UsuarioResponse> actualizar(@Valid @RequestBody PerfilRequest r, HttpServletRequest req) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(perfil.actualizar(CookiesSesion.leer(req, entorno), r));
    }

    @PostMapping("/eliminar")
    public ResponseEntity<Void> eliminar(@Valid @RequestBody EliminarCuentaRequest r, HttpServletRequest req) {
        perfil.eliminarCuenta(CookiesSesion.leer(req, entorno), r);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, CookiesSesion.crear(entorno, null).toString()).build();
    }

    @PostMapping("/contrasena")
    public ResponseEntity<Void> cambiarClave(@Valid @RequestBody CambioClavePerfilRequest r, HttpServletRequest req) {
        perfil.cambiarClave(CookiesSesion.leer(req, entorno), r);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, CookiesSesion.crear(entorno, null).toString()).build();
    }
}
