package com.ideario.banco.territorial.domain;

import java.util.Arrays;

public enum AgrupacionOds {
    MUNICIPIO("municipio"),
    DEPARTAMENTO("departamento"),
    CATEGORIA("categoria"),
    UNIVERSIDAD("universidad"),
    ANO("ano");

    private final String valor;

    AgrupacionOds(String valor) {
        this.valor = valor;
    }

    public String valor() {
        return valor;
    }

    public static AgrupacionOds desde(String valor) {
        return Arrays.stream(values())
                .filter(tipo -> tipo.valor.equals(valor))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Agrupación ODS no admitida"));
    }
}
