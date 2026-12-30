package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;

/**
 * El resultado del análisis y lo que costó producirlo.
 *
 * <p>Existe porque el coste <strong>no cabe</strong> en
 * {@link ResultadoDelAnalisis}: aquel es lo que se le enseña al ingeniero y se
 * guarda en {@code result_json}, y meterle las unidades consumidas lo convertiría
 * en dos cosas a la vez. Pero el coste tiene que salir del analizador de alguna
 * forma, porque es él —y solo él— quien ve cada llamada al proveedor, incluidos
 * los reintentos que se pagaron y cuyo resultado se descartó.
 *
 * <p>Sin este acarreo las unidades se quedaban en una variable local del
 * analizador y {@code project_analyses.input_units} acababa guardando el número
 * de bloques. Poner precio a un crédito sobre eso sería ponerlo sobre un dato
 * que no mide el gasto.
 *
 * @param resultado       lo analizado, ya verificado
 * @param unidadesEntrada unidades léxicas enviadas al proveedor, sumando todas
 *                        las llamadas del análisis
 * @param unidadesSalida  unidades léxicas devueltas por el proveedor, igual
 */
public record AnalisisRealizado(
        ResultadoDelAnalisis resultado,
        int unidadesEntrada,
        int unidadesSalida) {
}
