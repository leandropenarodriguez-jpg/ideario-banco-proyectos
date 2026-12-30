package com.ideario.banco.user.repository;

import java.time.Instant;

/**
 * Fila del listado de cuentas.
 *
 * <p>Se proyecta explícitamente y <strong>no</strong> se devuelve la entidad:
 * así el hash no puede escaparse por descuido al añadir un campo mañana. Lo que
 * no está en este registro no sale del servidor.
 */
public record FilaDeCuenta(
        long id,
        String nombre,
        String correo,
        String rol,
        String estadoCuenta,
        boolean activa,
        String suspension,
        boolean nivelSuperior,
        String institucion,
        String programa,
        Instant creadaEl) {
}
