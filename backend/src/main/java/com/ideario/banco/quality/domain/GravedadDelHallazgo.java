package com.ideario.banco.quality.domain;

import com.fasterxml.jackson.annotation.JsonValue;

/** Consecuencia real del hallazgo, no una valoración estética. */
public enum GravedadDelHallazgo {

    IMPIDE_ENVIAR("impide_enviar"),
    CONVIENE_CORREGIR("conviene_corregir"),
    INFORMATIVO("informativo");

    private final String valor;

    GravedadDelHallazgo(String valor) {
        this.valor = valor;
    }

    @JsonValue
    public String valor() {
        return valor;
    }
}
