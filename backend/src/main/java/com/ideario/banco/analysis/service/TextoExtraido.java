package com.ideario.banco.analysis.service;

/**
 * Resultado de extraer un documento.
 *
 * <p>Un documento que no se puede analizar —una imagen, un PDF escaneado sin
 * capa de texto— se registra como tal con su motivo, en vez de devolver texto
 * vacío. Vacío y «no analizable» no son lo mismo: lo primero significa que el
 * documento estaba en blanco y lo segundo que el sistema no supo leerlo, y
 * confundirlos haría que el análisis tratara la ausencia como un dato.
 */
public record TextoExtraido(String texto, boolean analizable, String motivoDeDescarte) {

    public static TextoExtraido de(String texto) {
        return new TextoExtraido(texto, true, null);
    }

    public static TextoExtraido noAnalizable(String motivo) {
        return new TextoExtraido("", false, motivo);
    }

    public int longitud() {
        return texto == null ? 0 : texto.length();
    }

    /** Sin el texto: es dato del usuario y esto puede acabar en un log. */
    @Override
    public String toString() {
        return "TextoExtraido{analizable=" + analizable
                + ", caracteres=" + longitud()
                + (motivoDeDescarte == null ? "" : ", motivo=" + motivoDeDescarte) + "}";
    }
}
