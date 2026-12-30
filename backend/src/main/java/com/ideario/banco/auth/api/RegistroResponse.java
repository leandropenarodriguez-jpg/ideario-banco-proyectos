package com.ideario.banco.auth.api;

import com.ideario.banco.user.domain.AccountStatus;
import com.ideario.banco.user.domain.UserEntity;

/**
 * Confirmación del alta. No lleva token —el usuario entra por {@code /login}—
 * ni el hash ni dato alguno de otras cuentas.
 *
 * <p>{@code requiereAprobacion} existe para que la interfaz pueda explicar la
 * espera del profesor: sin ese aviso, el usuario intenta entrar, recibe un 401
 * y cree que el registro falló.
 */
public record RegistroResponse(
        Long id, String nombre, String correo, String estadoCuenta, boolean requiereAprobacion) {

    public static RegistroResponse de(UserEntity usuario) {
        return new RegistroResponse(
                usuario.getId(),
                usuario.getFullName(),
                usuario.getEmail(),
                usuario.getAccountStatus().valorPersistido(),
                usuario.getAccountStatus() == AccountStatus.PENDIENTE);
    }
}
