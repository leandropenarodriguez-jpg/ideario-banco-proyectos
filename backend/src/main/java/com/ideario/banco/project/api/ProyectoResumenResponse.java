package com.ideario.banco.project.api;

import com.ideario.banco.project.domain.ProjectEntity;
import java.time.Instant;

/** Fila de listado: lo justo para pintar una tabla, sin el cuerpo de la ficha. */
public record ProyectoResumenResponse(
        Long id,
        String codigo,
        String titulo,
        String estado,
        Long categoriaId,
        Long grupoId,
        Instant creadoEl) {

    public static ProyectoResumenResponse de(ProjectEntity proyecto) {
        return new ProyectoResumenResponse(
                proyecto.getId(),
                proyecto.getCode(),
                proyecto.getTitle(),
                proyecto.getStatus().valorPersistido(),
                proyecto.getCategoryId(),
                proyecto.getGroupId(),
                proyecto.getCreatedAt());
    }
}
