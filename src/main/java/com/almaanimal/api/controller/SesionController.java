package com.almaanimal.api.controller;

import com.almaanimal.api.dto.SesionPublica;
import com.almaanimal.api.security.CookiesSesion;
import com.almaanimal.api.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.core.env.Environment;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class SesionController {
    private final AuthService auth;
    private final Environment entorno;
    public SesionController(AuthService auth, Environment entorno) { this.auth=auth; this.entorno=entorno; }
    @GetMapping("/csrf")
    public ResponseEntity<Map<String,String>> csrf(CsrfToken token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("token",token.getToken()));
    }
    @GetMapping("/sesion")
    public ResponseEntity<SesionPublica> consultar(HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auth.consultarSesion(CookiesSesion.leer(request,entorno)));
    }
    @PostMapping("/salir")
    public ResponseEntity<Void> salir(HttpServletRequest request) {
        auth.cerrarSesiones(CookiesSesion.leer(request,entorno));
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE,CookiesSesion.crear(entorno,null).toString())
                .cacheControl(CacheControl.noStore()).build();
    }
}
