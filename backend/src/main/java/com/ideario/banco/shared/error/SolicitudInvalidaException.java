package com.ideario.banco.shared.error;

/**
 * Separa un parámetro inválido (400) de una regla de negocio incumplida (422),
 * para que cada contrato conserve una semántica HTTP inequívoca.
 */
public class SolicitudInvalidaException extends DomainException {

    public SolicitudInvalidaException(String message) {
        super(message);
    }
}
