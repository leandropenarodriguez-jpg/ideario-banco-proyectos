package com.ideario.banco.territorial.domain;

import java.util.Arrays;

/** Espejo cerrado del CHECK de {@code projects.status} para filtros de lectura. */
public enum EstadoTerritorial {
    BORRADOR("borrador"),
    ENVIADO("enviado"),
    EN_REVISION("en_revision"),
    DEVUELTO("devuelto"),
    APROBADO("aprobado"),
    RECHAZADO("rechazado"),
    PUBLICADO("publicado"),
    ARCHIVADO("archivado");

    private final String valorPersistido;

    EstadoTerritorial(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public static EstadoTerritorial desde(String valor) {
        return Arrays.stream(values())
                .filter(estado -> estado.valorPersistido.equals(valor))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estado territorial no admitido"));
    }
}
