package com.ideario.banco.shared.error;

/**
 * Se distingue del acceso denegado porque un token cuya cuenta dejó de estar
 * vigente debe provocar una nueva autenticación, no presentar un 403 estable.
 */
public class SesionNoVigenteException extends DomainException {

    public SesionNoVigenteException() {
        super("La sesión no está vigente");
    }

    public SesionNoVigenteException(String message) {
        super(message);
    }
}
