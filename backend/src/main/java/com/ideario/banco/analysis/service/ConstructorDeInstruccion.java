package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Compone lo que se le dice al modelo y lo que se le pasa.
 *
 * <p>La instrucción insiste en la regla que no se negocia, pero <strong>no se
 * confía en que baste</strong>: la defensa real es el verificador de citas, que
 * comprueba después. Pedirlo aquí solo hace más probable que el modelo colabore.
 */
final class ConstructorDeInstruccion {

    private ConstructorDeInstruccion() {
    }

    static String para(InsumoDelAnalisis insumo, BloqueDeTexto bloque) {
        String dimensiones = java.util.Arrays.stream(DimensionDeRubrica.values())
                .map(dimension -> "- " + dimension.clave() + ": " + dimension.titulo())
                .collect(Collectors.joining("\n"));

        return """
                Evalúa una propuesta de proyecto académico contra las seis dimensiones \
                de la rúbrica:

                %s

                Reglas, sin excepción:

                1. Limítate a lo que la ficha y el texto contienen. No completes lo que \
                falte ni supongas lo que el autor "querría decir".
                2. Si una dimensión no tiene material en lo que se te ha dado, márcala \
                como "ausente" con la valoración vacía. Es una respuesta correcta, no un \
                fallo.
                3. Cada hallazgo debe citar su origen: el nombre del campo de la ficha, \
                o el índice del bloque de texto. Un hallazgo que no puedas citar no lo \
                incluyas.
                4. Devuelve las seis dimensiones siempre, en el esquema indicado.

                La ficha es la fuente principal; el texto de los documentos la \
                complementa, no la sustituye.
                """.formatted(dimensiones);
    }

    /**
     * El insumo del bloque: la ficha entera más este trozo de texto.
     *
     * <p>La ficha viaja en cada bloque a propósito. Sin ella, un bloque suelto no
     * se puede juzgar contra dimensiones como la coherencia entre problema,
     * objetivos y metodología, que solo tienen sentido sobre el conjunto.
     */
    static String insumoDe(InsumoDelAnalisis insumo, BloqueDeTexto bloque) {
        StringBuilder texto = new StringBuilder("## Ficha declarada\n\n");
        for (Map.Entry<String, String> campo : insumo.ficha().entrySet()) {
            if (campo.getValue() != null && !campo.getValue().isBlank()) {
                texto.append("- ").append(campo.getKey()).append(": ")
                        .append(campo.getValue()).append('\n');
            }
        }

        if (!insumo.documentosNoAnalizables().isEmpty()) {
            // Que el modelo sepa que hay anexos que no se pudieron leer, o
            // juzgará la completitud como si no existieran.
            texto.append("\n## Documentos adjuntos no legibles\n\n");
            insumo.documentosNoAnalizables()
                    .forEach(documento -> texto.append("- ").append(documento).append('\n'));
        }

        if (bloque.texto() != null && !bloque.texto().isBlank()) {
            texto.append("\n## Bloque de texto ").append(bloque.indice());
            if (bloque.documento() != null) {
                texto.append(" (documento: ").append(bloque.documento()).append(')');
            }
            texto.append("\n\n").append(bloque.texto()).append('\n');
        }
        return texto.toString();
    }
}
