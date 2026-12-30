package com.ideario.banco.territorial.repository;

import com.ideario.banco.territorial.domain.EstadoTerritorial;

/**
 * Filtros comunes: una sola definición evita divergencias entre capas.
 *
 * <p>Los dos territoriales van del mayor al menor y se acumulan: pedir el
 * departamento y el municipio a la vez no es contradictorio, devuelve los
 * proyectos de ese municipio si pertenece a ese departamento y ninguno si no.
 */
public record FiltroTerritorial(
        Long categoriaId,
        EstadoTerritorial estado,
        Long grupoId,
        Short ano,
        Long departamentoId,
        Long municipioId) {
}
