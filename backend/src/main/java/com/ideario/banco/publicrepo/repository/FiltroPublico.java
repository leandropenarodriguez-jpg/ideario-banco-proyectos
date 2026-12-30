package com.ideario.banco.publicrepo.repository;

/** Filtros combinables del listado público; un campo nulo no filtra. */
public record FiltroPublico(
        Long categoriaId,
        Long tipoId,
        Short ano,
        Long departamentoId,
        Long municipioId,
        Long facultadId,
        Long universidadId,
        String texto) {
}
