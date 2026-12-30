package com.ideario.banco.shared.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuración del motor de análisis.
 *
 * <p>A diferencia de {@code StorageProperties}, aquí la clave <strong>no</strong>
 * es obligatoria: el sistema tiene que arrancar sin ella y dejar el análisis
 * deshabilitado con un mensaje comprensible. Exigirla convertiría un módulo
 * opcional de Fase 2 en un requisito para levantar el sistema entero.
 *
 * @param apiKey        vacía o nula deshabilita el análisis
 * @param modelo        identificador exacto, para poder auditar qué respondió qué
 * @param tiempoMaximo  tope por llamada al proveedor
 * @param maxUnidadesPorAnalisis límite de gasto: un proyecto no puede consumir
 *                               sin techo, ni por un documento enorme ni por un
 *                               bucle de reintentos
 * @param maxReintentos reintentos ante fallo transitorio, con espera creciente
 * @param fallosParaAbrirCortafuegos fallos seguidos tras los que se deja de
 *                                   llamar al proveedor
 * @param descansoDelCortafuegos     cuánto se espera antes de volver a probar
 */
@Validated
@ConfigurationProperties("app.analisis")
public record AnalisisProperties(
        String endpoint,
        String apiKey,
        @NotBlank String modelo,
        @NotBlank String versionDelPrompt,
        @NotNull Duration tiempoMaximo,
        @Positive int maxUnidadesPorAnalisis,
        @Min(0) int maxReintentos,
        @Positive int fallosParaAbrirCortafuegos,
        @NotNull Duration descansoDelCortafuegos) {

    /** Sin clave no hay análisis, y eso es una configuración válida. */
    public boolean estaConfigurado() {
        return apiKey != null && !apiKey.isBlank();
    }

    public boolean tieneEndpoint() {
        return endpoint != null && !endpoint.isBlank();
    }

    /** Clave y endpoint. Con una sola de las dos no hay a quién llamar. */
    public boolean tieneProveedor() {
        return estaConfigurado() && tieneEndpoint();
    }

    /**
     * Nunca expone la clave: este registro acaba en trazas de arranque y de
     * configuración.
     */
    @Override
    public String toString() {
        return "AnalisisProperties{modelo=" + modelo
                + ", versionDelPrompt=" + versionDelPrompt
                + ", configurado=" + estaConfigurado() + "}";
    }
}
