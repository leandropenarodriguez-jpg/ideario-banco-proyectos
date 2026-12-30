package com.ideario.banco.territorial.domain;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RepresentacionTerritorial {
    CONTEO_PUNTUAL("conteo_puntual"),
    CALOR_BAJO("calor_bajo"),
    CALOR_MEDIO("calor_medio"),
    CALOR_ALTO("calor_alto");

    private final String valor;

    RepresentacionTerritorial(String valor) {
        this.valor = valor;
    }

    @JsonValue
    public String valor() {
        return valor;
    }
}
