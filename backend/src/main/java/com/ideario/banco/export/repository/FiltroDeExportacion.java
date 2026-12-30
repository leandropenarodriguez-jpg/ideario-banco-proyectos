package com.ideario.banco.export.repository;

import com.ideario.banco.project.domain.ProjectStatus;

/** Los mismos filtros del listado de administración; un campo nulo no filtra. */
public record FiltroDeExportacion(
        ProjectStatus estado, Long categoriaId, Long grupoId, String texto) {

    /** Descripción legible para el registro de auditoría. */
    public String descripcion() {
        StringBuilder resumen = new StringBuilder();
        if (estado != null) {
            resumen.append("estado=").append(estado.valorPersistido()).append(' ');
        }
        if (categoriaId != null) {
            resumen.append("categoria=").append(categoriaId).append(' ');
        }
        if (grupoId != null) {
            resumen.append("grupo=").append(grupoId).append(' ');
        }
        if (texto != null && !texto.isBlank()) {
            resumen.append("texto=").append(texto.strip());
        }
        return resumen.isEmpty() ? "sin filtros" : resumen.toString().strip();
    }
}
