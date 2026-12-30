package com.ideario.banco.analysis.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * Cómo opera el análisis, espejo del CHECK de {@code analysis_settings.mode}.
 *
 * <p>Se descartó explícitamente detener el análisis a mitad para editarlo: en
 * semiautomático se entrega <strong>completo</strong> y luego se edita. Un
 * análisis a medias no se puede juzgar, y pedirle a alguien que decida sobre él
 * es pedirle que decida a ciegas.
 */
public enum ModoDeAnalisis {

    /** La IA analiza y decide. La decisión queda marcada como automática. */
    AUTOMATICO("automatico"),

    /** La IA entrega el análisis completo; la persona lo revisa, edita y decide. */
    SEMIAUTOMATICO("semiautomatico"),

    /** IA desactivada. Todo humano. Es el modo con el que arranca el sistema. */
    MANUAL("manual");

    private static final Map<String, ModoDeAnalisis> POR_VALOR_PERSISTIDO;

    static {
        Map<String, ModoDeAnalisis> porValor = new HashMap<>();
        for (ModoDeAnalisis modo : values()) {
            porValor.put(modo.valorPersistido, modo);
        }
        POR_VALOR_PERSISTIDO = Map.copyOf(porValor);
    }

    private final String valorPersistido;

    ModoDeAnalisis(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    /** Si el modo permite que la máquina decida por sí sola. */
    public boolean decideLaMaquina() {
        return this == AUTOMATICO;
    }

    /** Si el modo lanza análisis. Manual no llama al motor en ningún caso. */
    public boolean usaLaIa() {
        return this != MANUAL;
    }

    public static ModoDeAnalisis desdeValorPersistido(String valor) {
        ModoDeAnalisis modo = POR_VALOR_PERSISTIDO.get(valor);
        if (modo == null) {
            throw new IllegalArgumentException("Modo de análisis desconocido: " + valor);
        }
        return modo;
    }
}
