package com.ideario.banco.shared.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class ValidadorDeEntornoDeProduccionTest {

    @Test
    void rechazaCombinacionDeProdYDemo() {
        MockEnvironment env = new MockEnvironment().withProperty("spring.profiles.active", "prod,demo");
        env.setActiveProfiles("prod", "demo");

        assertThatThrownBy(() -> new ValidadorDeEntornoDeProduccion(
                env, new CorsProperties(List.of("https://ideario.example.com"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("prod")
                .hasMessageContaining("demo");
    }

    @Test
    void rechazaOrigenHttpSinTlsEnProduccion() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new ValidadorDeEntornoDeProduccion(
                env, new CorsProperties(List.of("http://ideario.example.com"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("https://");
    }

    @Test
    void aceptaProduccionConHttpsYSinDemo() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatCode(() -> new ValidadorDeEntornoDeProduccion(
                env, new CorsProperties(List.of("https://banco-proyectos-xi.vercel.app"))))
                .doesNotThrowAnyException();
    }

    @Test
    void permiteLocalYDemoConHttpEnDesarrollo() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("local", "demo");

        assertThatCode(() -> new ValidadorDeEntornoDeProduccion(
                env, new CorsProperties(List.of("http://localhost:4200"))))
                .doesNotThrowAnyException();
    }
}
