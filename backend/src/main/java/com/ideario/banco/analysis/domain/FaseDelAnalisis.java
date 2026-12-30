package com.ideario.banco.analysis.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * En qué parte del trabajo está un análisis que ya arrancó.
 *
 * <p>No es un estado del ciclo de vida: {@link EstadoDelAnalisis} sigue siendo la
 * máquina, y esto vive <strong>dentro</strong> de {@code EN_PROCESO}. Mezclarlas
 * habría convertido dos conceptos con reglas distintas en uno solo: el estado
 * decide qué se puede hacer con el análisis, la fase solo cuenta por dónde va.
 *
 * <p><strong>Son dos y no más a propósito.</strong> Extraer el texto de los
 * documentos y evaluar los bloques son las únicas partes que tardan y las únicas
 * cuyo tamaño se conoce antes de empezar —cuántos adjuntos, cuántos bloques—.
 * El resto del flujo es instantáneo, y anunciarlo como fase daría un porcentaje
 * que salta del diez al noventa sin haber trabajado en medio, que es exactamente
 * la barra de progreso que nadie cree.
 */
public enum FaseDelAnalisis {

    /** Sacar texto de los adjuntos. El denominador son los documentos. */
    EXTRACCION("extraccion"),

    /** Preguntar al modelo bloque a bloque. El denominador son los bloques. */
    EVALUACION("evaluacion");

    private static final Map<String, FaseDelAnalisis> POR_VALOR_PERSISTIDO;

    static {
        Map<String, FaseDelAnalisis> porValor = new HashMap<>();
        for (FaseDelAnalisis fase : values()) {
            porValor.put(fase.valorPersistido, fase);
        }
        POR_VALOR_PERSISTIDO = Map.copyOf(porValor);
    }

    private final String valorPersistido;

    FaseDelAnalisis(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    /** Valor almacenado en {@code project_analyses.current_phase}, con CHECK. */
    public String valorPersistido() {
        return valorPersistido;
    }

    /**
     * Traduce lo que sale de la base.
     *
     * <p>Revienta ante un valor desconocido, igual que {@link EstadoDelAnalisis}
     * y a diferencia de {@code PasoDeBorrador}: un valor imposible aquí solo
     * puede venir de haber retirado una fase sin migrar sus filas, y seguir
     * adelante significaría enseñar un progreso sobre una fase que ya no existe.
     */
    public static FaseDelAnalisis desdeValorPersistido(String valor) {
        FaseDelAnalisis fase = POR_VALOR_PERSISTIDO.get(valor);
        if (fase == null) {
            throw new IllegalArgumentException("Fase de análisis desconocida: " + valor);
        }
        return fase;
    }
}
