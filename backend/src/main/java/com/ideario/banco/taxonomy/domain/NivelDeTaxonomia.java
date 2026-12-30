package com.ideario.banco.taxonomy.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * Niveles de la jerarquía académica, del más alto al más bajo.
 *
 * El segmento de ruta forma parte del contrato con el cliente
 * (`/taxonomia/facultades/{id}`), así que se declara aquí y no se deriva del
 * nombre de la constante: renombrar el enum no puede romper la API.
 */
public enum NivelDeTaxonomia {

    UNIVERSIDAD("universidades"),
    FACULTAD("facultades"),
    ASIGNATURA("asignaturas"),
    GRUPO("grupos");

    private static final Map<String, NivelDeTaxonomia> POR_SEGMENTO;

    static {
        Map<String, NivelDeTaxonomia> porSegmento = new HashMap<>();
        for (NivelDeTaxonomia nivel : values()) {
            porSegmento.put(nivel.segmento, nivel);
        }
        POR_SEGMENTO = Map.copyOf(porSegmento);
    }

    private final String segmento;

    NivelDeTaxonomia(String segmento) {
        this.segmento = segmento;
    }

    public String segmento() {
        return segmento;
    }

    /** Un segmento desconocido no es un nivel: lo resuelve el llamador como 404. */
    public static NivelDeTaxonomia desdeSegmento(String segmento) {
        NivelDeTaxonomia nivel = POR_SEGMENTO.get(segmento);
        if (nivel == null) {
            throw new IllegalArgumentException("Nivel de taxonomía desconocido: " + segmento);
        }
        return nivel;
    }
}
