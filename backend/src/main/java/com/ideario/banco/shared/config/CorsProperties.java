package com.ideario.banco.shared.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.cors")
public record CorsProperties(@NotEmpty List<String> allowedOrigins) {

    /**
     * La cadena de seguridad envía credenciales, y comodín + credenciales
     * anula CORS como control. Se rechaza al arrancar en lugar de fallar
     * petición a petición en producción.
     */
    @AssertTrue(message = "app.cors.allowed-origins no admite '*': enumere los orígenes exactos")
    public boolean isSinComodin() {
        return allowedOrigins == null || allowedOrigins.stream().noneMatch("*"::equals);
    }

    @AssertTrue(message = "app.cors.allowed-origins exige orígenes http(s) absolutos")
    public boolean isConEsquemaExplicito() {
        return allowedOrigins == null || allowedOrigins.stream()
                .allMatch(origen -> origen.startsWith("https://") || origen.startsWith("http://"));
    }
}
