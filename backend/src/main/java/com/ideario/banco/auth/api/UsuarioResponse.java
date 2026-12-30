package com.ideario.banco.auth.api;

import com.ideario.banco.user.service.CuentaAutenticable;
import java.util.Locale;

/**
 * Identidad del usuario en curso. No expone el hash, ni el estado de la cuenta,
 * ni ningún dato de terceros (RN-010).
 */
public record UsuarioResponse(
        Long id, String nombre, String correo, String rol, boolean nivelSuperior, Long tutorId) {

    public static UsuarioResponse de(CuentaAutenticable cuenta) {
        return new UsuarioResponse(
                cuenta.id(),
                cuenta.nombre(),
                cuenta.correo(),
                cuenta.rol().name().toLowerCase(Locale.ROOT),
                // Se lee de la fila del usuario, nunca de la petición. Que viaje
                // aquí solo permite al frontend decidir QUÉ DIBUJA; no permite
                // nada. Cada operación reservada al nivel superior se vuelve a
                // comprobar en el servidor, por identidad.
                cuenta.nivelSuperior(),
                cuenta.tutorId());
    }
}
