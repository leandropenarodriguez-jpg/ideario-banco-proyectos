package com.ideario.banco.review.domain;

import com.ideario.banco.project.domain.ProjectStatus;
import java.util.HashMap;
import java.util.Map;

/**
 * Decisiones posibles de una revisión administrativa (UC-03). Espejo del
 * CHECK de {@code project_reviews.decision}: el conjunto es cerrado y cada
 * decisión sabe a qué estado lleva el proyecto, para que revisión y máquina
 * de estados no puedan divergir.
 */
public enum ReviewDecision {

    DEVUELTO("devuelto", ProjectStatus.DEVUELTO),
    APROBADO("aprobado", ProjectStatus.APROBADO),
    RECHAZADO("rechazado", ProjectStatus.RECHAZADO);

    private static final Map<String, ReviewDecision> POR_VALOR_PERSISTIDO;

    static {
        Map<String, ReviewDecision> porValor = new HashMap<>();
        for (ReviewDecision decision : values()) {
            porValor.put(decision.valorPersistido, decision);
        }
        POR_VALOR_PERSISTIDO = Map.copyOf(porValor);
    }

    private final String valorPersistido;
    private final ProjectStatus estadoResultante;

    ReviewDecision(String valorPersistido, ProjectStatus estadoResultante) {
        this.valorPersistido = valorPersistido;
        this.estadoResultante = estadoResultante;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public ProjectStatus estadoResultante() {
        return estadoResultante;
    }

    public static ReviewDecision desdeValorPersistido(String valor) {
        ReviewDecision decision = POR_VALOR_PERSISTIDO.get(valor);
        if (decision == null) {
            throw new IllegalArgumentException("Decisión de revisión desconocida: " + valor);
        }
        return decision;
    }
}
