package com.ideario.banco.analysis.service;

import com.ideario.banco.shared.error.DomainException;

/**
 * La respuesta del modelo no encaja en el esquema o llega incompleta.
 *
 * <p>Provoca reintento y, agotados los intentos, marca el análisis como
 * fallido. <strong>Nunca</strong> se guarda una salida a medias como si fuera
 * válida: un análisis incompleto que se presenta como bueno es peor que no
 * tener análisis, porque el ingeniero confía en él.
 */
public class SalidaDelMotorInvalidaException extends DomainException {

    public SalidaDelMotorInvalidaException(String mensaje) {
        super(mensaje);
    }
}
