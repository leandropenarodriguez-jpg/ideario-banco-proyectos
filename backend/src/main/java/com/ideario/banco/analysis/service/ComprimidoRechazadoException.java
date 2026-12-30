package com.ideario.banco.analysis.service;

import com.ideario.banco.shared.error.DomainException;

/**
 * El comprimido no se abre porque incumple alguna defensa.
 *
 * <p>El mensaje dice cuál, para que el autor pueda corregir. No dice qué límite
 * exacto se superó: eso solo le sirve a quien está tanteando dónde está la
 * frontera.
 */
public class ComprimidoRechazadoException extends DomainException {

    public ComprimidoRechazadoException(String mensaje) {
        super(mensaje);
    }
}
