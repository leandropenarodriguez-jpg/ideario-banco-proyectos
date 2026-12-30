package com.ideario.banco.analysis.domain;

/**
 * Las seis dimensiones de la rúbrica (Planeación §8.2).
 *
 * <p>Conjunto cerrado y ordenado: el análisis se emite siempre con las seis, en
 * este orden, aunque alguna quede como ausente. Una salida con dimensiones
 * variables obligaría al frontend a adivinar qué falta y por qué.
 */
public enum DimensionDeRubrica {

    PLANTEAMIENTO("planteamiento",
            "Claridad y pertinencia del planteamiento del problema"),
    COHERENCIA("coherencia",
            "Coherencia entre problema, objetivos y metodología"),
    RIGOR("rigor",
            "Rigor metodológico y factibilidad"),
    VIABILIDAD("viabilidad",
            "Viabilidad técnica, de tiempo y de recursos"),
    IMPACTO("impacto",
            "Impacto esperado y pertinencia regional"),
    COMPLETITUD("completitud",
            "Completitud de la formulación");

    private final String clave;
    private final String titulo;

    DimensionDeRubrica(String clave, String titulo) {
        this.clave = clave;
        this.titulo = titulo;
    }

    public String clave() {
        return clave;
    }

    public String titulo() {
        return titulo;
    }
}
