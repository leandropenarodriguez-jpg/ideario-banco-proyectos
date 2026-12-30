package com.ideario.banco.quality.domain;

/**
 * Comprobaciones deterministas de calidad ejecutadas sobre un proyecto sin
 * invocar al motor de IA.
 */
public enum Capacidad {

    COMPLETITUD_FICHA("completitud_ficha"),
    CADENA_DE_VALOR("cadena_de_valor"),
    INDICADORES_MEDIBLES("indicadores_medibles"),
    COHERENCIA_TERRITORIAL("coherencia_territorial"),
    POSIBLE_DUPLICADO("posible_duplicado");

    private final String clave;

    Capacidad(String clave) {
        this.clave = clave;
    }

    public String clave() {
        return clave;
    }
}
