package com.ideario.banco.territorial.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class MapaTerritorialPropertiesTest {

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(Configuracion.class);

    @Test
    void unaFuenteOUnUmbralAusenteImpideElArranque() {
        contexto.withPropertyValues("app.mapa.style-url=https://example.test/style")
                .run(resultado -> assertThat(resultado).hasFailed());
    }

    @Test
    void unaEscalaDesordenadaImpideElArranque() {
        contexto.withPropertyValues(propiedadesValidas())
                .withPropertyValues("app.mapa.heat-medium-threshold=4")
                .run(resultado -> assertThat(resultado).hasFailed());
    }

    @Test
    void laConfiguracionCompletaYCoherenteSeEnlaza() {
        contexto.withPropertyValues(propiedadesValidas())
                .run(resultado -> {
                    assertThat(resultado).hasNotFailed();
                    assertThat(resultado.getBean(MapaTerritorialProperties.class)
                            .styleUrl()).hasToString("https://example.test/style");
                });
    }

    private static String[] propiedadesValidas() {
        return new String[] {
            "app.mapa.style-url=https://example.test/style",
            "app.mapa.heat-minimum-total-projects=20",
            "app.mapa.heat-minimum-municipalities=3",
            "app.mapa.heat-minimum-weight=5",
            "app.mapa.heat-low-threshold=5",
            "app.mapa.heat-medium-threshold=10",
            "app.mapa.heat-high-threshold=25"
        };
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(MapaTerritorialProperties.class)
    static class Configuracion {
    }
}
