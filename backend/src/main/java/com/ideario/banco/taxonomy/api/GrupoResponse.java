package com.ideario.banco.taxonomy.api;

import com.ideario.banco.taxonomy.domain.AcademicGroupEntity;

public record GrupoResponse(
        Long id, Long asignaturaId, String nombre, String codigo, String periodo, boolean activa) {

    public static GrupoResponse de(AcademicGroupEntity grupo) {
        return new GrupoResponse(
                grupo.getId(),
                grupo.getSubjectId(),
                grupo.getName(),
                grupo.getCode(),
                grupo.getTerm(),
                grupo.isActive());
    }
}
