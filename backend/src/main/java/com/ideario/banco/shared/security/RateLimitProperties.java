package com.ideario.banco.shared.security;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Límite de intentos de autenticación por IP (AGENTS.md §4).
 *
 * <p>Es configurable porque el valor correcto depende del despliegue: una
 * institución detrás de una sola IP de salida necesita un umbral mayor que un
 * acceso doméstico, y afinarlo no debería exigir recompilar.
 */
@Validated
@ConfigurationProperties("app.security.rate-limit")
public record RateLimitProperties(
        @Positive @DefaultValue("10") int maxAttempts,
        @NotNull @DefaultValue("5m") Duration window) {
}
