package com.ideario.banco.analysis.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Persiste el estado con el valor que impone el CHECK de la tabla. */
@Converter
public class EstadoDelAnalisisConverter implements AttributeConverter<EstadoDelAnalisis, String> {

    @Override
    public String convertToDatabaseColumn(EstadoDelAnalisis estado) {
        return estado == null ? null : estado.valorPersistido();
    }

    @Override
    public EstadoDelAnalisis convertToEntityAttribute(String valor) {
        return valor == null ? null : EstadoDelAnalisis.desdeValorPersistido(valor);
    }
}
