package com.ideario.banco.user.domain;

/**
 * Conjunto cerrado de roles del sistema (Planeación §2.5).
 *
 * <p>El visitante no aparece aquí: es un usuario anónimo, no una fila en
 * {@code users}. La constante se persiste tal cual en {@code roles.name},
 * restringida por CHECK.
 */
public enum RoleName {

    ADMINISTRADOR,
    ESTUDIANTE,
    PROFESOR;

    /** RN-002: el administrador nunca se asigna desde el registro público. */
    public boolean esAsignableEnRegistroPublico() {
        return this != ADMINISTRADOR;
    }

    /**
     * RF-002: la cuenta de profesor queda pendiente hasta que un administrador
     * la apruebe; la de estudiante se aprueba en el alta.
     */
    public AccountStatus estadoInicialDeCuenta() {
        return this == PROFESOR ? AccountStatus.PENDIENTE : AccountStatus.APROBADA;
    }
}
