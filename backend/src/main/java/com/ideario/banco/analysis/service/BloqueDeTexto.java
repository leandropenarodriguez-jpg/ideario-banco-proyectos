package com.ideario.banco.analysis.service;

/**
 * Un trozo de texto con su índice.
 *
 * <p>El índice no es decorativo: es la referencia con la que un hallazgo cita su
 * origen y contra la que el verificador comprueba que la cita apunta a algo que
 * de verdad se le pasó al modelo.
 *
 * @param indice   posición en la secuencia, desde cero
 * @param documento nombre del adjunto del que salió, para poder rastrearlo
 */
public record BloqueDeTexto(int indice, String documento, String texto) {

    /** Sin el texto: es dato del usuario y esto puede acabar en un log. */
    @Override
    public String toString() {
        return "BloqueDeTexto{indice=" + indice + ", documento=" + documento
                + ", caracteres=" + (texto == null ? 0 : texto.length()) + "}";
    }
}
