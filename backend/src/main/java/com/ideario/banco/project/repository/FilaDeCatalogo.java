package com.ideario.banco.project.repository;

import java.time.Instant;

/**
 * Una fila del catálogo, con los nombres ya resueltos.
 *
 * <p>La consulta trae los nombres en lugar de los identificadores porque la
 * tarjeta enseña «Ciencias Sociales» y «Riohacha», no un 7 y un 44. Resolverlos
 * después, fila por fila, serían tantas consultas como proyectos en la página.
 *
 * @param autorRol rol crudo de la cuenta; se traduce a tipo de autor al salir,
 *                 no aquí, para que la traducción viva en un solo sitio
 */
public record FilaDeCatalogo(
        Long id,
        String codigo,
        String titulo,
        String estado,
        Short ano,
        String categoria,
        Long tipoId,
        String tipo,
        String departamento,
        String municipio,
        Long autorId,
        String autorNombre,
        String autorRol,
        Instant creadoEl,
        Instant recibidoEl) {
}
