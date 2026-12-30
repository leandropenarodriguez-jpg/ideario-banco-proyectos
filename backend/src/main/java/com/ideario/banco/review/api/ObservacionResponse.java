package com.ideario.banco.review.api;

import com.ideario.banco.review.repository.HistorialRepository.FilaDeObservacion;
import java.time.Instant;

public record ObservacionResponse(String id, String contenido, String autor, Instant fecha) {

    public static ObservacionResponse de(FilaDeObservacion fila) {
        return new ObservacionResponse(
                String.valueOf(fila.id()), fila.contenido(), fila.autor(), fila.fecha());
    }
}
