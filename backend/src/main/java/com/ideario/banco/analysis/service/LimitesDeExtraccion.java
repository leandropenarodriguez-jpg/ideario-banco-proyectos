package com.ideario.banco.analysis.service;

import java.time.Duration;

/**
 * Topes de la extracción. Aquí se procesa contenido que sube un usuario, así
 * que cada uno existe por un ataque concreto y no por prudencia genérica.
 *
 * @param maxBytesPorDocumento   un documento enorme agota memoria al extraer
 * @param maxPaginas             un PDF de cien mil páginas no es un proyecto
 * @param maxEntradasDelComprimido muchas entradas pequeñas logran lo mismo que
 *                                 una grande
 * @param ratioMaximoDeCompresion la señal de una bomba: poco comprimido que se
 *                                convierte en muchísimo descomprimido
 * @param maxBytesDescomprimidos tope global del comprimido, porque el ratio
 *                               por entrada se puede esquivar repartiendo
 * @param tiempoMaximo           un documento construido para tardar bloquea el
 *                               proceso indefinidamente
 */
public record LimitesDeExtraccion(
        long maxBytesPorDocumento,
        int maxPaginas,
        int maxEntradasDelComprimido,
        int ratioMaximoDeCompresion,
        long maxBytesDescomprimidos,
        Duration tiempoMaximo) {

    /** Valores de partida, holgados para un proyecto académico real. */
    public static LimitesDeExtraccion porDefecto() {
        return new LimitesDeExtraccion(
                20L * 1024 * 1024,
                500,
                50,
                100,
                200L * 1024 * 1024,
                Duration.ofSeconds(60));
    }
}
