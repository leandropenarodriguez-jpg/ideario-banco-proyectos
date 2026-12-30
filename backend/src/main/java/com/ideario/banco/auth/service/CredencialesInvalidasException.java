package com.ideario.banco.auth.service;

import com.ideario.banco.shared.error.DomainException;

/**
 * Única excepción de un intento de autenticación fallido.
 *
 * <p>Es deliberadamente indistinguible: correo inexistente, contraseña
 * incorrecta, cuenta desactivada y cuenta pendiente producen esta misma
 * excepción con el mismo mensaje. Distinguirlas permitiría enumerar el
 * directorio de usuarios, que es en sí mismo un dato personal.
 */
public class CredencialesInvalidasException extends DomainException {

    static final String MENSAJE = "Correo o contraseña incorrectos";

    public CredencialesInvalidasException() {
        super(MENSAJE);
    }
}
