package com.ideario.banco.valuechain.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * Los dos tipos de indicador de la MGA.
 *
 * <p>No son etiquetas: cada uno cuelga de un sitio distinto y mide una cosa
 * distinta. El de <strong>producto</strong> mide el bien o servicio entregado;
 * el de <strong>gestión</strong> mide la ejecución de las actividades que lo
 * producen. Por eso el tipo determina de qué puede colgar, y el CHECK de la
 * tabla lo impone.
 */
public enum TipoDeIndicador {

    /** Cuelga de un producto. */
    PRODUCTO("producto"),
    /** Cuelga de una actividad. */
    GESTION("gestion");

    private static final Map<String, TipoDeIndicador> POR_VALOR;

    static {
        Map<String, TipoDeIndicador> porValor = new HashMap<>();
        for (TipoDeIndicador tipo : values()) {
            porValor.put(tipo.valorPersistido, tipo);
        }
        POR_VALOR = Map.copyOf(porValor);
    }

    private final String valorPersistido;

    TipoDeIndicador(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public boolean cuelgaDeProducto() {
        return this == PRODUCTO;
    }

    public static TipoDeIndicador desdeValorPersistido(String valor) {
        TipoDeIndicador tipo = POR_VALOR.get(valor);
        if (tipo == null) {
            throw new IllegalArgumentException("Tipo de indicador desconocido: " + valor);
        }
        return tipo;
    }
}
