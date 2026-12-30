package com.ideario.banco.ods.service;

import com.ideario.banco.ods.domain.ResultadoDeValidacionOds;
import java.util.List;

/** Solicitud escalar que el módulo review entrega a ODS. */
public record RevisionOdsSolicitada(Long declaracionId, List<Resultado> resultados) {

    public RevisionOdsSolicitada {
        resultados = resultados == null ? List.of() : List.copyOf(resultados);
    }

    public record Resultado(
            Long contribucionId, ResultadoDeValidacionOds resultado, String observacion) {
    }
}
