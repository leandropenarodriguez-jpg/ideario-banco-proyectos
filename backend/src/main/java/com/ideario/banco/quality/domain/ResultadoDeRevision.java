package com.ideario.banco.quality.domain;

import java.util.List;
import java.util.Objects;

/** Resultado acotado de una fotografía, agrupado por capacidad ejecutada. */
public record ResultadoDeRevision(
        Long proyectoId,
        List<RevisionDeCapacidad> capacidades,
        int totalHallazgos,
        boolean truncado) {

    public ResultadoDeRevision {
        proyectoId = Objects.requireNonNull(proyectoId, "proyectoId");
        capacidades = List.copyOf(capacidades == null ? List.of() : capacidades);
        if (totalHallazgos < 0) {
            throw new IllegalArgumentException("El total de hallazgos no puede ser negativo");
        }
    }

    public record RevisionDeCapacidad(
            Capacidad capacidad,
            int totalHallazgos,
            List<Hallazgo> hallazgos) {

        public RevisionDeCapacidad {
            capacidad = Objects.requireNonNull(capacidad, "capacidad");
            hallazgos = List.copyOf(hallazgos == null ? List.of() : hallazgos);
            if (totalHallazgos < hallazgos.size()) {
                throw new IllegalArgumentException(
                        "El total de una capacidad no puede ser menor que lo devuelto");
            }
        }
    }
}
