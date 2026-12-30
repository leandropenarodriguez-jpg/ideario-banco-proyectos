package com.ideario.banco.analysis.service;

import com.ideario.banco.shared.error.DomainException;

/**
 * El motor no puede atender: no hay clave ni endpoint, el cortafuegos lo apagó,
 * el proveedor falla de forma sostenida o el análisis se pasó del techo de gasto.
 *
 * <p>Es distinta de un error de negocio: el proyecto no tiene nada malo, es el
 * sistema el que no puede analizarlo ahora. El mensaje explica cuál de los casos
 * es, porque «no se pudo analizar» a secas no le sirve a nadie.
 */
public class MotorNoDisponibleException extends DomainException {

    public MotorNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
