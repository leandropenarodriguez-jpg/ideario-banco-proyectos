package com.ideario.banco.territorial.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Configuración obligatoria de la cartografía base y de la honestidad del mapa de calor. */
@Validated
@ConfigurationProperties("app.mapa")
public record MapaTerritorialProperties(
        @NotNull URI styleUrl,
        @Positive int heatMinimumTotalProjects,
        @Positive int heatMinimumMunicipalities,
        @Positive int heatMinimumWeight,
        @Positive int heatLowThreshold,
        @Positive int heatMediumThreshold,
        @Positive int heatHighThreshold) {

    /** Impide una leyenda imposible aunque cada valor aislado sea positivo. */
    @AssertTrue(message = "Los tramos del mapa de calor deben estar ordenados")
    public boolean isHeatScaleValid() {
        return heatLowThreshold < heatMediumThreshold
                && heatMediumThreshold < heatHighThreshold
                && heatMinimumWeight <= heatLowThreshold;
    }
}
