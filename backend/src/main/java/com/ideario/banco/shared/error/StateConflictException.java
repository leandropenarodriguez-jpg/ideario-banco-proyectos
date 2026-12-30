package com.ideario.banco.shared.error;

public class StateConflictException extends DomainException {

    public StateConflictException(String message) {
        super(message);
    }
}
