package com.ideario.banco.project.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persiste el estado con el valor en minúsculas que impone el CHECK de
 * {@code projects.status}, en lugar del nombre de la constante Java.
 */
@Converter
public class ProjectStatusConverter implements AttributeConverter<ProjectStatus, String> {

    @Override
    public String convertToDatabaseColumn(ProjectStatus estado) {
        return estado == null ? null : estado.valorPersistido();
    }

    @Override
    public ProjectStatus convertToEntityAttribute(String valor) {
        return valor == null ? null : ProjectStatus.desdeValorPersistido(valor);
    }
}
