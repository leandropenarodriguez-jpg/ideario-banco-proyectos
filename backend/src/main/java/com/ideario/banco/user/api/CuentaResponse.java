package com.ideario.banco.user.api;

import com.ideario.banco.user.domain.UserEntity;

/**
 * Estado de una cuenta tras una operación administrativa. Sin hash, sin tokens
 * y sin datos de terceros.
 *
 * <p>{@code nivelSuperior} se expone solo como lectura, para que la interfaz
 * pueda deshabilitar acciones imposibles. Que se vea aquí no significa que se
 * pueda escribir: no hay ningún cuerpo de entrada que lo acepte.
 */
public record CuentaResponse(
        Long id,
        String nombre,
        String correo,
        String estadoCuenta,
        boolean activa,
        String suspension,
        boolean nivelSuperior) {

    public static CuentaResponse de(UserEntity usuario) {
        return new CuentaResponse(
                usuario.getId(),
                usuario.getFullName(),
                usuario.getEmail(),
                usuario.getAccountStatus().valorPersistido(),
                usuario.isActive(),
                usuario.getSuspension().valorPersistido(),
                usuario.esNivelSuperior());
    }
}
