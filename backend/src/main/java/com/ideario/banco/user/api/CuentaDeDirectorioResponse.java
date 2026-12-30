package com.ideario.banco.user.api;

import com.ideario.banco.user.repository.FilaDeCuenta;
import java.time.Instant;
import java.util.Locale;

/**
 * Fila del directorio de cuentas. Sin hash y sin nada que no se pinte.
 *
 * <p>{@code nivelSuperior} viaja para que la interfaz pueda deshabilitar —y
 * explicar— las acciones imposibles sobre esas cuentas. Verlo no permite
 * tocarlas: el servidor lo rechaza por identidad.
 */
public record CuentaDeDirectorioResponse(
        Long id,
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

    public static CuentaDeDirectorioResponse de(FilaDeCuenta fila) {
        return new CuentaDeDirectorioResponse(
                fila.id(),
                fila.nombre(),
                fila.correo(),
                fila.rol().toLowerCase(Locale.ROOT),
                fila.estadoCuenta(),
                fila.activa(),
                fila.suspension(),
                fila.nivelSuperior(),
                fila.institucion(),
                fila.programa(),
                fila.creadaEl());
    }
}
