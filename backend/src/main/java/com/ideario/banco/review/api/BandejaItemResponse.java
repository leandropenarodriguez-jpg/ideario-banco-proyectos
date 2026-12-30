package com.ideario.banco.review.api;

import com.ideario.banco.review.repository.FilaDeBandeja;
import java.time.Instant;

/**
 * Fila de la bandeja con lo justo para decidir si abrir el proyecto sin tener
 * que abrirlo. El identificador viaja como texto: un {@code bigint} mayor que
 * 2^53 pierde precisión en JavaScript.
 */
public record BandejaItemResponse(
        String id,
        String codigo,
        String titulo,
        String estado,
        String autor,
        String grupo,
        String facultad,
        String categoria,
        Instant recibidoEl,
        int adjuntos) {

    public static BandejaItemResponse de(FilaDeBandeja fila) {
        return new BandejaItemResponse(
                String.valueOf(fila.id()),
                fila.codigo(),
                fila.titulo(),
                fila.estado(),
                fila.autor(),
                fila.grupo(),
                fila.facultad(),
                fila.categoria(),
                fila.recibidoEl(),
                fila.adjuntos());
    }
}
