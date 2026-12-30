package com.ideario.banco.review.api;

import com.ideario.banco.review.repository.HistorialRepository.FilaDeHistorial;
import java.time.Instant;

/**
 * {@code estadoAnterior} es nulo solo en la creación del borrador.
 *
 * <p>{@code automatica} distingue lo que decidió el análisis de lo que decidió
 * una persona. El autor sigue siendo quien autorizó el análisis —la columna no
 * admite nulos—, así que sin esta marca el historial contaría que revisó a mano
 * un proyecto que no llegó a abrir.
 *
 * <p>{@code autorrevision} señala que quien movió el proyecto es su propio
 * autor. Viaja hasta la respuesta porque el historial es donde se revisa lo que
 * pasó: una marca guardada que no se muestra no vigila nada.
 */
public record HistorialResponse(
        String estadoAnterior, String estadoNuevo, String autor,
        boolean automatica, boolean autorrevision, String revertidaPor,
        String motivoReversion, Instant fecha) {

    public static HistorialResponse de(FilaDeHistorial fila) {
        return new HistorialResponse(
                fila.estadoAnterior(), fila.estadoNuevo(), fila.autor(),
                fila.automatica(), fila.autorrevision(), fila.revertidaPor(),
                fila.motivoReversion(), fila.fecha());
    }
}
