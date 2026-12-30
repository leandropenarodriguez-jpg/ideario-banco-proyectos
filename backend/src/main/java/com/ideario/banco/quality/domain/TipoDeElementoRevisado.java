package com.ideario.banco.quality.domain;

import com.fasterxml.jackson.annotation.JsonValue;

/** Sitios concretos a los que la interfaz puede llevar al autor. */
public enum TipoDeElementoRevisado {

    CAMPO("campo"),
    CADENA_DE_VALOR("cadena_de_valor"),
    CAUSA("causa"),
    OBJETIVO("objetivo"),
    PRODUCTO("producto"),
    ACTIVIDAD("actividad"),
    INDICADOR("indicador"),
    UBICACION("ubicacion"),
    PROYECTO_PUBLICADO("proyecto_publicado");

    private final String valor;

    TipoDeElementoRevisado(String valor) {
        this.valor = valor;
    }

    @JsonValue
    public String valor() {
        return valor;
    }
}
