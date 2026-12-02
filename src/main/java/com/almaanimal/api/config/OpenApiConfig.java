package com.almaanimal.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA = "bearerAuth";

    @Bean
    public OpenAPI openAPI() {

        return new OpenAPI()

                .info(new Info()
                        .title("Alma Animal API")
                        .version("v1")
                        .description(
                                "API REST de Alma Animal, plataforma de comercio " +
                                        "electrónico de preparados florales para animales. " +
                                        "Permite gestionar usuarios, productos, categorías " +
                                        "y pedidos. Para probar los endpoints protegidos, " +
                                        "inicia sesión en /api/v1/auth/login y utiliza " +
                                        "el token JWT mediante el botón Authorize."
                        )
                )

                .components(
                        new Components().addSecuritySchemes(
                                ESQUEMA,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                        )
                )

                .addSecurityItem(
                        new SecurityRequirement().addList(ESQUEMA)
                );
    }
}