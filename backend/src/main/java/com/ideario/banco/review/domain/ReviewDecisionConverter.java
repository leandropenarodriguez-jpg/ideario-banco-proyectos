package com.ideario.banco.review.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persiste la decisión con el valor en minúsculas que impone el CHECK de
 * {@code project_reviews.decision}.
 */
@Converter
public class ReviewDecisionConverter implements AttributeConverter<ReviewDecision, String> {

    @Override
    public String convertToDatabaseColumn(ReviewDecision decision) {
        return decision == null ? null : decision.valorPersistido();
    }

    @Override
    public ReviewDecision convertToEntityAttribute(String valor) {
        return valor == null ? null : ReviewDecision.desdeValorPersistido(valor);
    }
}
