package com.ideario.banco.taxonomy.api;

import com.ideario.banco.taxonomy.domain.FacultyEntity;

public record FacultadResponse(
        Long id, Long universidadId, String nombre, String codigo, boolean activa) {

    public static FacultadResponse de(FacultyEntity facultad) {
        return new FacultadResponse(
                facultad.getId(),
                facultad.getUniversityId(),
                facultad.getName(),
                facultad.getCode(),
                facultad.isActive());
    }
}
