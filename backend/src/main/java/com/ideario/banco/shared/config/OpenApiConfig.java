package com.ideario.banco.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI idearioOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Ideario - Banco de Proyectos")
                .description("API del banco, repositorio y gestión de proyectos académicos")
                .version("v1"));
    }
}
