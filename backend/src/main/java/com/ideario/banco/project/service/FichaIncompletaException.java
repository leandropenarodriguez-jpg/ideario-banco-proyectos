package com.ideario.banco.project.service;

import com.ideario.banco.shared.error.DomainException;
import com.ideario.banco.shared.error.ValidationError;
import java.util.List;

/**
 * El envío se rechaza con <em>todos</em> los campos que faltan, no con el
 * primero: el autor tiene que poder corregir de una sola pasada, y el frontend
 * ya pinta la lista completa que viaja en {@code errors}.
 */
public class FichaIncompletaException extends DomainException {

    private final transient List<ValidationError> errores;

    public FichaIncompletaException(List<ValidationError> errores) {
        super("La ficha está incompleta: faltan " + errores.size()
                + (errores.size() == 1 ? " campo obligatorio" : " campos obligatorios"));
        this.errores = List.copyOf(errores);
    }

    public List<ValidationError> errores() {
        return errores;
    }
}
