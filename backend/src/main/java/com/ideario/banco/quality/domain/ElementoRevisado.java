package com.ideario.banco.quality.domain;

import java.util.Objects;

/** Referencia estable y legible al elemento que el autor debe revisar. */
public record ElementoRevisado(
        TipoDeElementoRevisado tipo,
        String identificador,
        String nombre) {

    public ElementoRevisado {
        tipo = Objects.requireNonNull(tipo, "tipo");
        identificador = textoExigido(identificador, "identificador");
        nombre = textoExigido(nombre, "nombre");
    }

    private static String textoExigido(String valor, String campo) {
        String limpio = valor == null ? "" : valor.strip();
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El " + campo + " del elemento es obligatorio");
        }
        return limpio;
    }
}
