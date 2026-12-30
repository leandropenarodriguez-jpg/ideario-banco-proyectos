package com.ideario.banco.analysis.service;

/**
 * Lo que el análisis concluye sobre un proyecto, en los términos que el módulo
 * de validación entiende.
 *
 * <p>Es deliberadamente pobre: un sí o un no, y por qué. La rúbrica completa
 * queda guardada aparte y es lo que se consulta para revisar la decisión; lo que
 * cruza la frontera del módulo es solo esto, porque {@code review} no tiene por
 * qué saber qué es una dimensión ni cómo se puntúa.
 *
 * @param aprueba si el proyecto pasa; un {@code false} devuelve, nunca rechaza
 * @param motivo  qué se le dice al autor, que es quien lo va a leer
 */
public record VeredictoDelAnalisis(boolean aprueba, String motivo) {
}
