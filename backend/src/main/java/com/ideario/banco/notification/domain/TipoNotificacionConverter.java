package com.ideario.banco.notification.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persiste el tipo con el valor en minúsculas que impone el CHECK de
 * {@code user_notifications.type}.
 */
@Converter
public class TipoNotificacionConverter implements AttributeConverter<TipoNotificacion, String> {

    @Override
    public String convertToDatabaseColumn(TipoNotificacion tipo) {
        return tipo == null ? null : tipo.valorPersistido();
    }

    @Override
    public TipoNotificacion convertToEntityAttribute(String valor) {
        return valor == null ? null : TipoNotificacion.desdeValorPersistido(valor);
    }
}
