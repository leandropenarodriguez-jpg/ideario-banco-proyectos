package com.ideario.banco.user.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persiste el estado de cuenta con el valor en minúsculas que impone el CHECK
 * de {@code users.account_status}.
 */
@Converter
public class AccountStatusConverter implements AttributeConverter<AccountStatus, String> {

    @Override
    public String convertToDatabaseColumn(AccountStatus estado) {
        return estado == null ? null : estado.valorPersistido();
    }

    @Override
    public AccountStatus convertToEntityAttribute(String valor) {
        return valor == null ? null : AccountStatus.desdeValorPersistido(valor);
    }
}
