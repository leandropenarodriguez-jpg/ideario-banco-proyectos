package com.ideario.banco.taxonomy.api;

import com.ideario.banco.taxonomy.domain.UniversityEntity;

public record UniversidadResponse(
        Long id, String nombre, String sigla, Long municipioId, boolean activa) {

    public static UniversidadResponse de(UniversityEntity universidad) {
        return new UniversidadResponse(
                universidad.getId(),
                universidad.getName(),
                universidad.getAcronym(),
                universidad.getMunicipalityId(),
                universidad.isActive());
    }
}
