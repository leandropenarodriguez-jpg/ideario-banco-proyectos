package com.ideario.banco.analysis.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Persiste el modo con el valor que impone el CHECK de la tabla. */
@Converter
public class ModoDeAnalisisConverter implements AttributeConverter<ModoDeAnalisis, String> {

    @Override
    public String convertToDatabaseColumn(ModoDeAnalisis modo) {
        return modo == null ? null : modo.valorPersistido();
    }

    @Override
    public ModoDeAnalisis convertToEntityAttribute(String valor) {
        return valor == null ? null : ModoDeAnalisis.desdeValorPersistido(valor);
    }
}
