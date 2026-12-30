package com.ideario.banco.analysis.service;

/**
 * Lo que hace falta para ejecutar un análisis ya encolado.
 *
 * @param analisisId      fila de {@code project_analyses} que hay que rellenar
 * @param proyectoId      qué se analiza
 * @param actorId         quién lanzó el análisis; si la máquina decide, es la
 *                        persona que queda como revisor, porque la columna no
 *                        admite nulos y alguien autorizó que esto ocurriera
 * @param decideLaMaquina si al terminar se aplica la decisión sin esperar a
 *                        nadie. Se resuelve al lanzar y no al terminar: la
 *                        decisión se toma bajo el modo que estaba vigente cuando
 *                        se autorizó, no bajo el que alguien ponga entretanto
 */
public record EncargoDeAnalisis(
        Long analisisId, Long proyectoId, Long actorId, boolean decideLaMaquina) {
}
