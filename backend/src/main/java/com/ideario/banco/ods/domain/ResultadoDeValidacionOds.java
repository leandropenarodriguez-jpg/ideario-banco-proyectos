package com.ideario.banco.ods.domain;

import java.util.Arrays;

/** Decisión humana sobre una contribución, espejo del CHECK de V15. */
public enum ResultadoDeValidacionOds {
    VALIDADA("validada"),
    OBJETADA("objetada");

    private final String valorPersistido;

    ResultadoDeValidacionOds(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public static ResultadoDeValidacionOds desdeValorPersistido(String valor) {
        return Arrays.stream(values())
                .filter(resultado -> resultado.valorPersistido.equals(valor))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Resultado de validación ODS desconocido: " + valor));
    }
}
