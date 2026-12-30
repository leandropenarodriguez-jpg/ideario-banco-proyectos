package com.ideario.banco.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class SecurityPropertiesTest {

    @Test
    void corsRechazaElComodinYLosOrigenesSinEsquema() {
        assertThat(new CorsProperties(List.of("*")).isSinComodin()).isFalse();
        assertThat(new CorsProperties(List.of("localhost:4200")).isConEsquemaExplicito()).isFalse();
        CorsProperties valido = new CorsProperties(List.of("http://localhost:4200"));
        assertThat(valido.isSinComodin()).isTrue();
        assertThat(valido.isConEsquemaExplicito()).isTrue();
    }

    @Test
    void elSecretoJwtSeMideEnBytesNoEnCaracteres() {
        JwtProperties corto = new JwtProperties(
                "a".repeat(31), Duration.ofMinutes(15), Duration.ofDays(30));
        assertThat(corto.isSecretoSuficiente()).isFalse();

        JwtProperties suficiente = new JwtProperties(
                "a".repeat(32), Duration.ofMinutes(15), Duration.ofDays(30));
        assertThat(suficiente.isSecretoSuficiente()).isTrue();
    }

    @Test
    void losTtlDebenSerPositivosYElDeAccesoMenorQueElDeRefresco() {
        assertThat(new JwtProperties("a".repeat(32), Duration.ZERO, Duration.ofDays(30))
                .isVigenciasCoherentes()).isFalse();
        assertThat(new JwtProperties("a".repeat(32), Duration.ofDays(31), Duration.ofDays(30))
                .isVigenciasCoherentes()).isFalse();
        assertThat(new JwtProperties("a".repeat(32), Duration.ofMinutes(15), Duration.ofDays(30))
                .isVigenciasCoherentes()).isTrue();
    }
}
