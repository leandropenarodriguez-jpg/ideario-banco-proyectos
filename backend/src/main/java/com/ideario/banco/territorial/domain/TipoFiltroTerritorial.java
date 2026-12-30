package com.ideario.banco.territorial.domain;

import java.util.Arrays;

public enum TipoFiltroTerritorial {
    CATEGORIA("categoria"),
    ESTADO("estado"),
    GRUPO("grupo"),
    ANO("ano");

    private final String valor;

    TipoFiltroTerritorial(String valor) {
        this.valor = valor;
    }

    public String valor() {
        return valor;
    }

    public static TipoFiltroTerritorial desde(String valor) {
        return Arrays.stream(values())
                .filter(tipo -> tipo.valor.equals(valor))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Tipo de filtro no admitido"));
    }
}
