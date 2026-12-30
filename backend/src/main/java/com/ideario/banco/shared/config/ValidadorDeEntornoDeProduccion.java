package com.ideario.banco.shared.config;

import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Guardia de arranque para producción.
 *
 * <p>Va anotada con {@code @Lazy(false)} para ejecutarse al arrancar incluso
 * cuando el perfil {@code prod} habilita inicialización perezosa.
 */
@Component
@Lazy(false)
public class ValidadorDeEntornoDeProduccion {

    public ValidadorDeEntornoDeProduccion(Environment environment, CorsProperties corsProperties) {
        if (!environment.matchesProfiles("prod")) {
            return;
        }
        if (environment.matchesProfiles("demo")) {
            throw new IllegalStateException(
                    "No se permite activar los perfiles 'prod' y 'demo' simultáneamente: "
                            + "las cuentas y credenciales de demostración no deben ejecutarse en producción");
        }
        boolean hayOrigenInseguro = corsProperties.allowedOrigins().stream()
                .anyMatch(origen -> !origen.startsWith("https://"));
        if (hayOrigenInseguro) {
            throw new IllegalStateException(
                    "En el perfil 'prod', todos los orígenes de app.cors.allowed-origins deben usar https://");
        }
    }
}
