package com.ideario.banco.analysis.domain;

import java.util.HashMap;
import java.util.Map;

/** Estados por los que pasa un análisis, espejo del CHECK de la tabla. */
public enum EstadoDelAnalisis {

    /** Encolado, todavía sin empezar. */
    PENDIENTE("pendiente"),
    EN_PROCESO("en_proceso"),
    COMPLETADO("completado"),
    /** Terminó mal y se sabe por qué; nunca guarda resultado a medias. */
    FALLIDO("fallido"),
    /** Reemplazado por un reanálisis posterior; se conserva por auditoría. */
    DESCARTADO("descartado");

    private static final Map<String, EstadoDelAnalisis> POR_VALOR_PERSISTIDO;

    static {
        Map<String, EstadoDelAnalisis> porValor = new HashMap<>();
        for (EstadoDelAnalisis estado : values()) {
            porValor.put(estado.valorPersistido, estado);
        }
        POR_VALOR_PERSISTIDO = Map.copyOf(porValor);
    }

    private final String valorPersistido;

    EstadoDelAnalisis(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public boolean haTerminado() {
        return this == COMPLETADO || this == FALLIDO || this == DESCARTADO;
    }

    public static EstadoDelAnalisis desdeValorPersistido(String valor) {
        EstadoDelAnalisis estado = POR_VALOR_PERSISTIDO.get(valor);
        if (estado == null) {
            throw new IllegalArgumentException("Estado de análisis desconocido: " + valor);
        }
        return estado;
    }
}
