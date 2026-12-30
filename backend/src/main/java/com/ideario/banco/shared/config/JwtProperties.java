package com.ideario.banco.shared.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.security.jwt")
public record JwtProperties(
        @NotBlank @Size(min = 32) String secret,
        @NotNull Duration accessTokenTtl,
        @NotNull Duration refreshTokenTtl) {

    /** HS256 exige una clave de al menos 256 bits reales, no 32 caracteres. */
    @AssertTrue(message = "app.security.jwt.secret debe tener al menos 256 bits (32 bytes)")
    public boolean isSecretoSuficiente() {
        return secret == null || secret.getBytes(StandardCharsets.UTF_8).length >= 32;
    }

    @AssertTrue(message = "los TTL de los tokens deben ser positivos y el de acceso menor que el de refresco")
    public boolean isVigenciasCoherentes() {
        if (accessTokenTtl == null || refreshTokenTtl == null) {
            return true;
        }
        return !accessTokenTtl.isZero() && !accessTokenTtl.isNegative()
                && refreshTokenTtl.compareTo(accessTokenTtl) > 0;
    }
}
