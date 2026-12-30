package com.ideario.banco.review.api;

import com.ideario.banco.review.repository.HistorialRepository.FilaDeAutorrevision;
import java.time.Instant;

/**
 * Una decisión que alguien tomó sobre un proyecto del que es autor.
 *
 * <p>El identificador viaja como texto por la misma razón que en el resto de
 * respuestas: un {@code long} de 19 dígitos pierde precisión al llegar a
 * JavaScript, y un identificador redondeado apunta a otro proyecto.
 */
public record AutorrevisionResponse(
        String proyectoId, String codigo, String titulo, String decision,
        String revisor, boolean automatica, Instant fecha) {

    public static AutorrevisionResponse de(FilaDeAutorrevision fila) {
        return new AutorrevisionResponse(
                String.valueOf(fila.proyectoId()), fila.codigo(), fila.titulo(),
                fila.decision(), fila.revisor(), fila.automatica(), fila.fecha());
    }
}
