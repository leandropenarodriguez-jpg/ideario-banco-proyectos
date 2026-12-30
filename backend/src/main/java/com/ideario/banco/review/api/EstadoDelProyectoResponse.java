package com.ideario.banco.review.api;

import com.ideario.banco.project.domain.ProjectStatus;

/** Resultado de una operación que solo mueve el estado del proyecto. */
public record EstadoDelProyectoResponse(String id, String estado) {

    public static EstadoDelProyectoResponse de(Long proyectoId, ProjectStatus estado) {
        return new EstadoDelProyectoResponse(String.valueOf(proyectoId), estado.valorPersistido());
    }
}
