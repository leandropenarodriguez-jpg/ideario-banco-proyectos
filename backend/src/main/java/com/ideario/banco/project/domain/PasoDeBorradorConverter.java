package com.ideario.banco.project.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persiste el paso con la clave que impone el CHECK de
 * {@code projects.draft_step}, no con el nombre de la constante Java.
 *
 * <p>La lectura es tolerante —{@link PasoDeBorrador#desdeValorGuardado}— y la
 * escritura no tiene por dónde equivocarse, porque sale del enum. El motivo de
 * la asimetría está escrito en el enum: un marcador ilegible no puede impedir
 * abrir el borrador.
 */
@Converter
public class PasoDeBorradorConverter implements AttributeConverter<PasoDeBorrador, String> {

    @Override
    public String convertToDatabaseColumn(PasoDeBorrador paso) {
        return paso == null ? PasoDeBorrador.primero().valorPersistido() : paso.valorPersistido();
    }

    @Override
    public PasoDeBorrador convertToEntityAttribute(String valor) {
        return valor == null ? PasoDeBorrador.primero() : PasoDeBorrador.desdeValorGuardado(valor);
    }
}
