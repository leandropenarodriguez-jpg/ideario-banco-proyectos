package com.ideario.banco.analysis.service;

/**
 * Lo que devuelve el motor, con lo necesario para auditar coste y comparar
 * calidad entre versiones.
 *
 * <p>Las unidades consumidas, el modelo y la versión del prompt no son
 * telemetría opcional: sin ellas no se puede saber cuánto cuesta el análisis ni
 * si una versión nueva del prompt mejoró o empeoró.
 *
 * @param contenido    respuesta cruda del modelo, sin interpretar
 * @param modelo       identificador exacto del modelo que respondió
 * @param unidadesEntrada unidades léxicas del insumo
 * @param unidadesSalida  unidades léxicas de la respuesta
 * @param duracionMs   lo que tardó la llamada
 */
public record RespuestaDelMotor(
        String contenido,
        String modelo,
        int unidadesEntrada,
        int unidadesSalida,
        long duracionMs) {

    /**
     * Sin el contenido: esta representación puede acabar en un log y el texto
     * del proyecto es dato del usuario (AGENTS.md §4).
     */
    @Override
    public String toString() {
        return "RespuestaDelMotor{modelo=" + modelo
                + ", unidadesEntrada=" + unidadesEntrada
                + ", unidadesSalida=" + unidadesSalida
                + ", duracionMs=" + duracionMs + "}";
    }
}
