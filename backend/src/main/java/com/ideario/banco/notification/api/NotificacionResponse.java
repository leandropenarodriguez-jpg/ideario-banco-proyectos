package com.ideario.banco.notification.api;

import com.ideario.banco.notification.repository.BandejaDeNotificaciones.FilaDeNotificacion;
import java.time.Instant;

/**
 * Una notificación tal como la pinta la campana.
 *
 * <p>Lleva el texto ya resuelto por el frontend a partir del tipo, no una frase
 * armada aquí: los mensajes al usuario viven en la interfaz y aquí viaja el
 * hecho. Los identificadores van como texto, como el resto del contrato.
 */
public record NotificacionResponse(
        String id,
        String tipo,
        String proyectoId,
        String codigoProyecto,
        String tituloProyecto,
        String cuentaId,
        String nombreCuenta,
        boolean leida,
        Instant fecha) {

    public static NotificacionResponse de(FilaDeNotificacion fila) {
        return new NotificacionResponse(
                String.valueOf(fila.id()),
                fila.tipo(),
                fila.proyectoId() == null ? null : String.valueOf(fila.proyectoId()),
                fila.codigoProyecto(),
                fila.tituloProyecto(),
                fila.cuentaId() == null ? null : String.valueOf(fila.cuentaId()),
                fila.nombreCuenta(),
                fila.leida(),
                fila.fecha());
    }
}
