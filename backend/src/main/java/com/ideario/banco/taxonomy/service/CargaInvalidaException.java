package com.ideario.banco.taxonomy.service;

import com.ideario.banco.shared.error.ValidationError;
import java.util.List;

/**
 * La carga se rechaza completa, con todos los errores encontrados y su ruta
 * dentro del JSON, para que el administrador corrija de una sola vez.
 */
public class CargaInvalidaException extends RuntimeException {

    private final transient List<ValidationError> errores;

    public CargaInvalidaException(List<ValidationError> errores) {
        super("La carga de taxonomía no es válida");
        this.errores = List.copyOf(errores);
    }

    public List<ValidationError> errores() {
        return errores;
    }
}
