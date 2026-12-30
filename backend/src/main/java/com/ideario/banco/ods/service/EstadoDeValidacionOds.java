package com.ideario.banco.ods.service;

public enum EstadoDeValidacionOds {
    SIN_DECLARACION("sin_declaracion"),
    SIN_VALIDAR("sin_validar"),
    VALIDADA("validada"),
    OBJETADA("objetada");

    private final String valor;

    EstadoDeValidacionOds(String valor) {
        this.valor = valor;
    }

    public String valor() {
        return valor;
    }
}
