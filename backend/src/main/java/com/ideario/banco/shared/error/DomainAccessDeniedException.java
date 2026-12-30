package com.ideario.banco.shared.error;

public class DomainAccessDeniedException extends DomainException {

    public DomainAccessDeniedException(String message) {
        super(message);
    }
}
