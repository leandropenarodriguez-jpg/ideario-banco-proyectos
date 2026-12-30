package com.ideario.banco.review.repository;

import java.time.Instant;

/**
 * Proyección de una fila de la bandeja.
 *
 * <p>Se lee con SQL y no navegando entidades porque la fila cruza cinco módulos
 * —proyecto, autor, taxonomía, catálogo y adjuntos— y ninguna entidad JPA puede
 * salir del módulo que la posee (AGENTS.md §3). Traerlas para componer en Java
 * además produciría una consulta por fila.
 */
public record FilaDeBandeja(
        long id,
        String codigo,
        String titulo,
        String estado,
        String autor,
        String grupo,
        String facultad,
        String categoria,
        Instant recibidoEl,
        int adjuntos) {
}
