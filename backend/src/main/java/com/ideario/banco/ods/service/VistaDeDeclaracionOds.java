package com.ideario.banco.ods.service;

import java.time.Instant;
import java.util.List;

/** Proyección escalar; ninguna entidad JPA sale del módulo. */
public record VistaDeDeclaracionOds(
        Long declaracionId,
        Integer version,
        boolean requiereDeclaracion,
        Long declaradaPorId,
        Instant declaradaEl,
        EstadoDeValidacionOds estadoValidacion,
        Long validadaPorId,
        String validadaPor,
        Instant validadaEl,
        String via,
        List<Contribucion> contribuciones) {

    public record Contribucion(
            Long id,
            short numeroOds,
            String nombreOds,
            String color,
            boolean principal,
            String contribucion,
            boolean automatica,
            Long analisisId,
            EstadoDeValidacionOds estadoValidacion,
            String observacion) {
    }
}
