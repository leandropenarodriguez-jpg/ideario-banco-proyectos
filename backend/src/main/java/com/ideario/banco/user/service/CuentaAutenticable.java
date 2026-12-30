package com.ideario.banco.user.service;

import com.ideario.banco.user.domain.RoleName;

/**
 * Instantánea de una cuenta para el módulo de autenticación. Cruza la frontera
 * del módulo como dato, no como entidad JPA.
 *
 * <p>{@code puedeAutenticarse} ya viene resuelto por {@code UserEntity}: quien
 * consume este registro no vuelve a interpretar `active` ni `account_status`,
 * de modo que la regla existe una sola vez.
 */
public record CuentaAutenticable(
        Long id,
        String nombre,
        String correo,
        String passwordHash,
        RoleName rol,
        boolean puedeAutenticarse,
        /**
         * Marca de propietario del software. Sale de la fila, jamás de nada que
         * envíe el cliente. Viaja al frontend solo para que sepa <em>qué
         * dibujar</em>; quien autoriza sigue siendo el backend, que la comprueba
         * por identidad en cada operación.
         */
        boolean nivelSuperior,
        /** Docente a cargo elegido por el estudiante al registrarse, si aplica. */
        Long tutorId) {

    public CuentaAutenticable(
            Long id,
            String nombre,
            String correo,
            String passwordHash,
            RoleName rol,
            boolean puedeAutenticarse,
            boolean nivelSuperior) {
        this(id, nombre, correo, passwordHash, rol, puedeAutenticarse, nivelSuperior, null);
    }

    /** El hash nunca puede acabar en un log ni en una traza. */
    @Override
    public String toString() {
        return "CuentaAutenticable{id=" + id + ", rol=" + rol
                + ", puedeAutenticarse=" + puedeAutenticarse + "}";
    }
}
