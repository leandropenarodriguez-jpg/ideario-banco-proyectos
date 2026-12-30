package com.ideario.banco.taxonomy.service;

/** La contraseña presentada para reautenticar la operación no es válida. */
public class ReautenticacionInvalidaException extends RuntimeException {

    public ReautenticacionInvalidaException() {
        super("La contraseña no es válida");
    }
}
