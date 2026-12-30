package com.ideario.banco.analysis.domain;

import java.util.List;

/**
 * Salida estructurada del análisis, tal como se guarda en
 * {@code project_analyses.result_json}.
 *
 * <p>Nada de texto libre que haya que interpretar: cada hallazgo es un dato con
 * su origen. La investigación que precedió a este bloque es la razón de que la
 * cita sea obligatoria — validar el esquema garantiza la <em>forma</em> pero no
 * los <em>valores</em>: ningún modelo evaluado pasa del 80% de exactitud de
 * valores aun emitiendo JSON perfectamente válido. Esa brecha es invención
 * dentro del esquema, y solo se detecta comprobando que lo afirmado se puede
 * rastrear hasta el insumo.
 */
public record ResultadoDelAnalisis(
        String versionDelPrompt,
        String modelo,
        List<ValoracionDeDimension> dimensiones) {

    /**
     * Qué se pudo decir de una dimensión.
     *
     * <p>{@code AUSENTE} no es un fallo del análisis: es el resultado correcto
     * cuando el proyecto no aporta material para juzgar esa dimensión. Es
     * justamente lo que impide que el modelo rellene el hueco.
     */
    public enum Estado {
        VALORADA,
        AUSENTE
    }

    public record ValoracionDeDimension(
            DimensionDeRubrica dimension,
            Estado estado,
            /** Vacío si la dimensión está ausente. */
            String valoracion,
            List<Hallazgo> hallazgos,
            List<String> recomendaciones,
            Confianza confianza) {
    }

    public enum Confianza {
        ALTA,
        MEDIA,
        BAJA
    }

    /**
     * Una observación concreta y de dónde salió.
     *
     * <p>Sin {@code origen} el hallazgo no se guarda. No es una preferencia de
     * formato: es lo que permite al ingeniero verificar, y sin verificación la
     * herramienta no es auditable.
     */
    public record Hallazgo(String observacion, OrigenDelHallazgo origen) {
    }

    /**
     * De dónde sale una observación: un campo de la ficha o un bloque de texto
     * extraído, con su posición.
     */
    public record OrigenDelHallazgo(Tipo tipo, String referencia) {

        public enum Tipo {
            /** Un campo de la ficha estructurada, p. ej. `metodologia`. */
            CAMPO_DE_FICHA,
            /** Un bloque del texto extraído, identificado por su índice. */
            BLOQUE_DE_TEXTO
        }
    }
}
