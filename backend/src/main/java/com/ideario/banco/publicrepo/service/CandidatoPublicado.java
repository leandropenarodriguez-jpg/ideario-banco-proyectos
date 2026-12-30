package com.ideario.banco.publicrepo.service;

import java.util.Objects;

/** Datos públicos mínimos que otra funcionalidad puede usar para comparar títulos. */
public record CandidatoPublicado(
        String codigo, String titulo, String enlace, int porcentajeParecido) {

    public CandidatoPublicado {
        codigo = Objects.requireNonNull(codigo, "codigo");
        titulo = Objects.requireNonNull(titulo, "titulo");
        enlace = Objects.requireNonNull(enlace, "enlace");
        if (porcentajeParecido < 1 || porcentajeParecido > 100) {
            throw new IllegalArgumentException(
                    "El porcentaje del candidato debe estar entre 1 y 100");
        }
    }
}
