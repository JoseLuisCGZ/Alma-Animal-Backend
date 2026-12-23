package com.almaanimal.api.config;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import com.almaanimal.api.security.JwtAuthFilter;
import com.almaanimal.api.security.LimiteAutenticacionFilter;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
public class SecurityConfig {
    private final JwtAuthFilter jwtAuthFilter;
    private final String origenesPermitidos;
    private final boolean pedidosPrueba;
    private final boolean googlePrueba;
    private final boolean modoLocal;
    private final boolean webhookPrueba;
    private final boolean pagosInvitadosPrueba;
    private static final String WEBHOOK_MP = "/api/v1/pagos/mercadopago/webhook";

    public SecurityConfig(JwtAuthFilter jwtAuthFilter,
                          @Value("${app.cors.allowed-origins}") String origenesPermitidos,
                          @Value("${app.orders.local-test-enabled:false}") boolean pedidosPrueba,
                          Environment entorno) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.origenesPermitidos = origenesPermitidos;
        this.modoLocal = entorno.acceptsProfiles(Profiles.of("local & !prod"));
        this.pedidosPrueba = pedidosPrueba && modoLocal;
        this.pagosInvitadosPrueba = this.pedidosPrueba
                && entorno.getProperty("app.payments.mercadopago.orders-local-enabled", Boolean.class, false);
        this.webhookPrueba = modoLocal
                && entorno.getProperty("app.payments.mercadopago.orders-local-enabled", Boolean.class, false)
                && entorno.getProperty("app.payments.mercadopago.webhook-local-enabled", Boolean.class, false);
        this.googlePrueba = modoLocal
                && entorno.getProperty("app.auth.google.local-test-enabled", Boolean.class, false);
    }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        CookieCsrfTokenRepository tokens = new CookieCsrfTokenRepository();
        tokens.setCookieName(modoLocal ? "alma_csrf" : "__Host-alma_csrf");
        tokens.setCookiePath("/");
        tokens.setCookieCustomizer(c -> c.httpOnly(true).secure(!modoLocal).sameSite("Lax"));
        // El token se obtiene mediante GET /auth/csrf, no leyendo document.cookie.
        http.csrf(csrf -> {
                    csrf.csrfTokenRepository(tokens).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler());
                    if (webhookPrueba) csrf.ignoringRequestMatchers(
                            request -> "POST".equals(request.getMethod())
                                    && (request.getContextPath() + WEBHOOK_MP).equals(request.getRequestURI()));
                })
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
                    if (webhookPrueba) auth.requestMatchers(HttpMethod.POST, WEBHOOK_MP).permitAll();
                    auth.requestMatchers(WEBHOOK_MP, WEBHOOK_MP + "/**").denyAll();
                    String[] documentacion = {"/swagger-ui", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml"};
                    if (modoLocal) {
                        auth.requestMatchers(documentacion).permitAll();
                    } else {
                        auth.requestMatchers(documentacion).denyAll();
                    }
                    auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                    // La identidad invitada no otorga ROLE_CLIENTE. CSRF sigue activo.
                    if (pedidosPrueba) {
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/invitados/iniciar", "/api/v1/invitados/reenviar",
                                "/api/v1/invitados/confirmar", "/api/v1/invitados/salir").anonymous();
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/invitados/sesion").anonymous();
                    }
                    if (pagosInvitadosPrueba) {
                        auth.requestMatchers(HttpMethod.GET, "/api/v1/invitados/pedidos",
                                "/api/v1/invitados/pedidos/{id}", "/api/v1/invitados/pedidos/solicitud/{clave}",
                                "/api/v1/invitados/pedidos/{id}/pago").anonymous();
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/invitados/pedidos",
                                "/api/v1/invitados/pedidos/{id}/pago/iniciar",
                                "/api/v1/invitados/pedidos/{id}/pago/sincronizar",
                                "/api/v1/invitados/pedidos/{id}/pago/cancelar").anonymous();
                    }
                    auth.requestMatchers("/api/v1/invitados", "/api/v1/invitados/**").denyAll();
                    auth
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/salir").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/sesion").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/renovar").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/auth/perfil").hasRole("CLIENTE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/perfil/contrasena", "/api/v1/auth/perfil/eliminar").hasRole("CLIENTE")
                        .requestMatchers("/api/v1/auth/perfil", "/api/v1/auth/perfil/**").denyAll();
                    if (googlePrueba) {
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/google", "/api/v1/auth/google/registro").permitAll();
                    }
                    auth.requestMatchers("/api/v1/auth/google", "/api/v1/auth/google/**").denyAll()
                        .requestMatchers("/api/v1/auth/registro").denyAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login",
                                "/api/v1/auth/correo/solicitar", "/api/v1/auth/correo/confirmar",
                                "/api/v1/auth/codigo/iniciar", "/api/v1/auth/codigo/reenviar", "/api/v1/auth/codigo/confirmar").permitAll()
                        .requestMatchers("/api/v1/auditoria", "/api/v1/auditoria/**").denyAll()
                        .requestMatchers("/api/v1/contacto", "/api/v1/contacto/**").denyAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/categorias/gestion").hasAnyRole("ADMINISTRADOR", "VENDEDOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/productos/**", "/api/v1/categorias").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/envios/tarifas", "/api/v1/envios/tarifas/**").permitAll()
                        .requestMatchers("/api/v1/envios/**").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/productos", "/api/v1/productos/con-imagenes").hasAnyRole("ADMINISTRADOR", "VENDEDOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/productos/{id}", "/api/v1/productos/{id}/con-imagenes").hasAnyRole("ADMINISTRADOR", "VENDEDOR")
                        // DELETE actual desactiva el producto; no elimina su historial.
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/productos/{id}").hasAnyRole("ADMINISTRADOR", "VENDEDOR")
                        .requestMatchers("/api/v1/descuentos", "/api/v1/descuentos/**").hasAnyRole("ADMINISTRADOR", "VENDEDOR")
                        .requestMatchers("/api/v1/productos/**", "/api/v1/categorias/**",
                                "/api/v1/usuarios", "/api/v1/usuarios/**").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/boletas/mias/solicitud/{clave}").hasRole("CLIENTE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/boletas/mias").authenticated();
                    if (pedidosPrueba) {
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/boletas").hasRole("CLIENTE");
                    } else {
                        auth.requestMatchers(HttpMethod.POST, "/api/v1/boletas").denyAll();
                    }
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/boletas", "/api/v1/boletas/**")
                            .hasAnyRole("ADMINISTRADOR", "VENDEDOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/boletas/{id}/estado", "/api/v1/boletas/{id}/seguimiento")
                            .hasAnyRole("ADMINISTRADOR", "VENDEDOR")
                        .requestMatchers("/api/v1/boletas/**").hasRole("ADMINISTRADOR")
                        .anyRequest().authenticated();
                })
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> escribirError(res,
                                HttpServletResponse.SC_UNAUTHORIZED, "Debes iniciar sesión"))
                        .accessDeniedHandler((req, res, ex) -> escribirError(res,
                                HttpServletResponse.SC_FORBIDDEN, "No tienes permisos para esta acción")))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new LimiteAutenticacionFilter(), JwtAuthFilter.class);
        return http.build();
    }

    @Bean
    public FilterRegistrationBean<JwtAuthFilter> registroServletJwt(JwtAuthFilter filtro) {
        FilterRegistrationBean<JwtAuthFilter> registro = new FilterRegistrationBean<>(filtro);
        registro.setEnabled(false); // Solo se ejecuta dentro de SecurityFilterChain.
        return registro;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(origenesPermitidos.split(","))
                .map(String::trim).filter(o -> !o.isEmpty()).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", config);
        return fuente;
    }

    private static void escribirError(HttpServletResponse res, int estado, String mensaje) throws IOException {
        res.setStatus(estado);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"error\":\"" + mensaje + "\"}");
    }
}
