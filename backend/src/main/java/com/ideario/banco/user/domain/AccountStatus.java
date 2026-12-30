package com.ideario.banco.user.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * Estado de aprobación de la cuenta (RF-002, postcondición de UC-01).
 *
 * <p>Es independiente de {@code users.active}: una cuenta puede estar pendiente
 * de aprobación sin haber sido desactivada, y una aprobada puede desactivarse
 * después. Confundir ambos conceptos impide expresar el flujo del profesor.
 */
public enum AccountStatus {

    PENDIENTE("pendiente"),
    APROBADA("aprobada"),
    RECHAZADA("rechazada");

    private static final Map<String, AccountStatus> POR_VALOR_PERSISTIDO;

    static {
        Map<String, AccountStatus> porValor = new HashMap<>();
        for (AccountStatus estado : values()) {
            porValor.put(estado.valorPersistido, estado);
        }
        POR_VALOR_PERSISTIDO = Map.copyOf(porValor);
    }

    private final String valorPersistido;

    AccountStatus(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public static AccountStatus desdeValorPersistido(String valor) {
        AccountStatus estado = POR_VALOR_PERSISTIDO.get(valor);
        if (estado == null) {
            throw new IllegalArgumentException("Estado de cuenta desconocido: " + valor);
        }
        return estado;
    }

    /** RN-001: solo una cuenta aprobada puede autenticarse. */
    public boolean permiteAutenticacion() {
        return this == APROBADA;
    }
}
