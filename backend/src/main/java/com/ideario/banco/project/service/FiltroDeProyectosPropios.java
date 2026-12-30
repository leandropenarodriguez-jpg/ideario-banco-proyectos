package com.ideario.banco.project.service;

import com.ideario.banco.project.domain.BandejaDelAutor;
import com.ideario.banco.project.domain.ProjectStatus;
import java.util.Objects;
import java.util.Set;

/**
 * Consulta privada del autor, cuyo dueño es obligatorio por construcción.
 *
 * <p>No es una variante opcional de {@link FiltroDeCatalogo}: olvidar el dueño
 * en una lectura propia no debe compilar ni degradarse al catálogo completo.
 */
public record FiltroDeProyectosPropios(
        Long autorId,
        BandejaDelAutor bandeja,
        FiltroDeCatalogo filtro) {

    public FiltroDeProyectosPropios {
        Objects.requireNonNull(autorId, "autorId");
        Objects.requireNonNull(bandeja, "bandeja");
        Objects.requireNonNull(filtro, "filtro");
    }

    public Set<ProjectStatus> estadosEfectivos() {
        return bandeja.estadosEfectivos(filtro.estados());
    }
}
