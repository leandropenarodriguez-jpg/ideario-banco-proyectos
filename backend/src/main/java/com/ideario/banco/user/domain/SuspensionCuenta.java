package com.ideario.banco.user.domain;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Grado de suspensión de una cuenta. Es distinto de {@code active}: aquella es
 * la baja lógica (RN-007) y esta una medida de moderación reversible.
 *
 * <p>Hay dos grados porque cortar el acceso entero a quien satura el sistema
 * también le impide consultar lo suyo, y eso castiga de más. La suspensión de
 * envío frena el daño sin quitarle su trabajo de la vista.
 */
public enum SuspensionCuenta {

    NINGUNA("ninguna"),
    /** No puede iniciar sesión. */
    TOTAL("total"),
    /** Entra y consulta, pero no crea ni envía proyectos. */
    ENVIO("envio");

    private static final Map<String, SuspensionCuenta> POR_VALOR_PERSISTIDO;

    static {
        Map<String, SuspensionCuenta> porValor = new HashMap<>();
        for (SuspensionCuenta grado : values()) {
            porValor.put(grado.valorPersistido, grado);
        }
        POR_VALOR_PERSISTIDO = Collections.unmodifiableMap(porValor);
    }

    private final String valorPersistido;

    SuspensionCuenta(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public static SuspensionCuenta desdeValorPersistido(String valor) {
        SuspensionCuenta grado = POR_VALOR_PERSISTIDO.get(valor);
        if (grado == null) {
            throw new IllegalArgumentException("Grado de suspensión desconocido: " + valor);
        }
        return grado;
    }

    public boolean permiteAutenticacion() {
        return this != TOTAL;
    }

    /** Solo una cuenta sin suspensión alguna puede crear y enviar proyectos. */
    public boolean permiteEnviarProyectos() {
        return this == NINGUNA;
    }
}
