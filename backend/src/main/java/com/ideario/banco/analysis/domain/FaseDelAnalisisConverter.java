package com.ideario.banco.analysis.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persiste la fase con la clave que impone el CHECK de
 * {@code project_analyses.current_phase}, no con el nombre de la constante Java.
 *
 * <p>Nulo es válido en los dos sentidos: un análisis que todavía no arrancó, o
 * que ya terminó, no está en ninguna fase.
 */
@Converter
public class FaseDelAnalisisConverter implements AttributeConverter<FaseDelAnalisis, String> {

    @Override
    public String convertToDatabaseColumn(FaseDelAnalisis fase) {
        return fase == null ? null : fase.valorPersistido();
    }

    @Override
    public FaseDelAnalisis convertToEntityAttribute(String valor) {
        return valor == null ? null : FaseDelAnalisis.desdeValorPersistido(valor);
    }
}
