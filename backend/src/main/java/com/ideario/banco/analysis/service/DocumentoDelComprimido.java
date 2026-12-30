package com.ideario.banco.analysis.service;

/** Un documento sacado de un comprimido, ya validado. */
public record DocumentoDelComprimido(String nombre, byte[] contenido) {

    /** Sin el contenido: esta representación puede acabar en un log. */
    @Override
    public String toString() {
        return "DocumentoDelComprimido{nombre=" + nombre
                + ", bytes=" + (contenido == null ? 0 : contenido.length) + "}";
    }
}
