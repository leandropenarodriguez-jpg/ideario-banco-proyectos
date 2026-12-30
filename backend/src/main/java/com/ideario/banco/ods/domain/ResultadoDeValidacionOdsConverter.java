package com.ideario.banco.ods.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class ResultadoDeValidacionOdsConverter
        implements AttributeConverter<ResultadoDeValidacionOds, String> {

    @Override
    public String convertToDatabaseColumn(ResultadoDeValidacionOds attribute) {
        return attribute == null ? null : attribute.valorPersistido();
    }

    @Override
    public ResultadoDeValidacionOds convertToEntityAttribute(String dbData) {
        return dbData == null ? null : ResultadoDeValidacionOds.desdeValorPersistido(dbData);
    }
}
