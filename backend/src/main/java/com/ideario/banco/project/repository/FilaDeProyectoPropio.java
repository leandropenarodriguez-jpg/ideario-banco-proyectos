package com.ideario.banco.project.repository;

import java.time.Instant;

/** Fila privada del autor, sin repetir su identidad ni exponer claves internas. */
public record FilaDeProyectoPropio(
        Long id,
        String codigo,
        String titulo,
        String estado,
        /**
         * Paso donde quedó el borrador. Sale en la misma consulta y no en una
         * llamada por tarjeta: sesenta borradores en pantalla serían sesenta
         * viajes para pintar un número.
         */
        String pasoGuardado,
        Short ano,
        String categoria,
        String departamento,
        String municipio,
        Instant creadoEl,
        /**
         * Última escritura. En la bandeja de borradores es <em>el</em> dato para
         * elegir cuál se retoma: entre cuatro borradores sin enviar, el que se
         * tocó hace una hora y el de hace tres meses no se eligen igual.
         */
        Instant actualizadoEl,
        Instant recibidoEl) {
}
