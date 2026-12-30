package com.ideario.banco.review.repository;

import com.ideario.banco.project.domain.ProjectStatus;

/**
 * Filtros combinables de la bandeja; un campo nulo no filtra.
 *
 * <p>{@code estado} solo acota entre los que ya esperan decisión: la bandeja no
 * muestra otros estados aunque se pidan.
 */
public record FiltroDeBandeja(
        ProjectStatus estado, Long categoriaId, Long facultadId, Long grupoId) {

    public static FiltroDeBandeja sinFiltro() {
        return new FiltroDeBandeja(null, null, null, null);
    }
}
