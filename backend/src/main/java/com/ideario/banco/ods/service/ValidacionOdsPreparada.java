package com.ideario.banco.ods.service;

import com.ideario.banco.ods.domain.ResultadoDeValidacionOds;
import java.util.List;

/** Resultado ya comprobado; solo contiene escalares y puede cruzar a review. */
public record ValidacionOdsPreparada(
        Long proyectoId, Long declaracionId, List<Resultado> resultados) {

    public ValidacionOdsPreparada {
        resultados = resultados == null ? List.of() : List.copyOf(resultados);
        if ((proyectoId == null) != (declaracionId == null)) {
            throw new IllegalArgumentException(
                    "Proyecto y declaración deben estar presentes a la vez");
        }
        if (declaracionId == null && !resultados.isEmpty()) {
            throw new IllegalArgumentException(
                    "Una validación ausente no puede contener resultados");
        }
    }

    public static ValidacionOdsPreparada ninguna() {
        return new ValidacionOdsPreparada(null, null, List.of());
    }

    public boolean existe() {
        return declaracionId != null;
    }

    public record Resultado(
            Long contribucionId, ResultadoDeValidacionOds resultado, String observacion) {
    }
}
