package com.ideario.banco.taxonomy.api;

import com.ideario.banco.taxonomy.domain.SubjectEntity;

public record AsignaturaResponse(
        Long id, Long facultadId, String nombre, String codigo, boolean activa) {

    public static AsignaturaResponse de(SubjectEntity asignatura) {
        return new AsignaturaResponse(
                asignatura.getId(),
                asignatura.getFacultyId(),
                asignatura.getName(),
                asignatura.getCode(),
                asignatura.isActive());
    }
}
