package com.ideario.banco.quality.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ResultadoDeRevision;
import java.util.List;

/** Contrato HTTP de una revisión instantánea; no es una entidad ni se persiste. */
public record RevisionDeterministaResponse(
        Long proyectoId,
        List<CapacidadRevisada> capacidades,
        int totalHallazgos,
        boolean truncado) {

    public static RevisionDeterministaResponse de(ResultadoDeRevision resultado) {
        return new RevisionDeterministaResponse(
                resultado.proyectoId(),
                resultado.capacidades().stream().map(CapacidadRevisada::de).toList(),
                resultado.totalHallazgos(),
                resultado.truncado());
    }

    public record CapacidadRevisada(
            String capacidad,
            int totalHallazgos,
            List<HallazgoResponse> hallazgos) {

        static CapacidadRevisada de(ResultadoDeRevision.RevisionDeCapacidad revision) {
            return new CapacidadRevisada(
                    revision.capacidad().clave(),
                    revision.totalHallazgos(),
                    revision.hallazgos().stream().map(HallazgoResponse::de).toList());
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record HallazgoResponse(
            ElementoResponse elemento,
            String gravedad,
            String queHacer,
            Integer porcentajeParecido,
            String enlace) {

        static HallazgoResponse de(Hallazgo hallazgo) {
            return new HallazgoResponse(
                    new ElementoResponse(
                            hallazgo.elemento().tipo().valor(),
                            hallazgo.elemento().identificador(),
                            hallazgo.elemento().nombre()),
                    hallazgo.gravedad().valor(),
                    hallazgo.queHacer(),
                    hallazgo.porcentajeParecido(),
                    hallazgo.enlace());
        }
    }

    public record ElementoResponse(String tipo, String identificador, String nombre) {
    }
}
