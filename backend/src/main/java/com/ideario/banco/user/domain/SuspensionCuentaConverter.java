package com.ideario.banco.user.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persiste el grado de suspensión con el valor en minúsculas que impone el
 * CHECK de {@code users.suspension}.
 */
@Converter
public class SuspensionCuentaConverter implements AttributeConverter<SuspensionCuenta, String> {

    @Override
    public String convertToDatabaseColumn(SuspensionCuenta grado) {
        return grado == null ? null : grado.valorPersistido();
    }

    @Override
    public SuspensionCuenta convertToEntityAttribute(String valor) {
        return valor == null ? null : SuspensionCuenta.desdeValorPersistido(valor);
    }
}
