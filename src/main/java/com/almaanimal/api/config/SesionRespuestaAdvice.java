package com.almaanimal.api.config;

import com.almaanimal.api.controller.AuthController;
import com.almaanimal.api.controller.GoogleAuthController;
import com.almaanimal.api.dto.AuthResponse;
import com.almaanimal.api.dto.SesionPublica;
import com.almaanimal.api.security.CookiesSesion;
import com.almaanimal.api.security.JwtService;
import org.springframework.core.MethodParameter;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

@RestControllerAdvice(assignableTypes = {AuthController.class, GoogleAuthController.class})
public class SesionRespuestaAdvice implements ResponseBodyAdvice<Object> {
    private final Environment entorno;
    private final JwtService jwt;
    public SesionRespuestaAdvice(Environment entorno, JwtService jwt) { this.entorno=entorno; this.jwt=jwt; }
    @Override public boolean supports(MethodParameter tipo, Class<? extends HttpMessageConverter<?>> convertidor) {
        return AuthResponse.class.equals(tipo.getParameterType());
    }
    @Override public Object beforeBodyWrite(Object cuerpo, MethodParameter tipo, MediaType media,
            Class<? extends HttpMessageConverter<?>> convertidor, ServerHttpRequest req, ServerHttpResponse res) {
        if (!(cuerpo instanceof AuthResponse a)) return cuerpo;
        long vence=jwt.leer(a.token()).getExpiration().getTime();
        res.getHeaders().add(HttpHeaders.SET_COOKIE, CookiesSesion.crear(entorno,a.token()).toString());
        res.getHeaders().setCacheControl("no-store");
        return new SesionPublica(a.usuario(),vence);
    }
}
