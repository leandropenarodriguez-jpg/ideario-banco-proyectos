package com.ideario.banco.analysis.service;

import java.time.Duration;
import java.util.Optional;

/**
 * El proveedor falló <em>esta vez</em>: saturación, corte de red, tiempo agotado
 * o un error suyo.
 *
 * <p>Es distinta de una clave equivocada o de una petición mal formada, que
 * fallarán igual las veces que se repitan. Esa diferencia es la que decide si se
 * reintenta o no, y por eso vive en el tipo y no en el texto del mensaje: leer
 * mensajes para decidir es lo que se rompe en cuanto alguien reescribe uno.
 *
 * <p>Hereda de {@link MotorNoDisponibleException} porque, agotados los
 * reintentos, para quien llama significan lo mismo: no hay análisis ahora. Lo
 * que cambia es solo el camino hasta ahí.
 */
public class FalloTransitorioDelMotor extends MotorNoDisponibleException {

    private final transient Duration esperaSugerida;

    public FalloTransitorioDelMotor(String mensaje) {
        this(mensaje, null);
    }

    /**
     * @param esperaSugerida lo que el proveedor pidió esperar (cabecera
     *                       {@code Retry-After}); nulo si no dijo nada
     */
    public FalloTransitorioDelMotor(String mensaje, Duration esperaSugerida) {
        super(mensaje);
        this.esperaSugerida = esperaSugerida;
    }

    public Optional<Duration> esperaSugerida() {
        return Optional.ofNullable(esperaSugerida);
    }
}
