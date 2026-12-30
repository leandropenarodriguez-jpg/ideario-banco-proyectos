package com.ideario.banco.publicrepo.repository;

import java.util.HashMap;
import java.util.Map;

/**
 * Ordenaciones admitidas en el listado público.
 *
 * <p>Conjunto <strong>cerrado</strong>: la cláusula SQL nunca se compone con
 * texto que venga del cliente. Un campo de orden sin validar es inyección en el
 * {@code ORDER BY}, que ningún parámetro preparado puede atajar porque ahí no
 * caben marcadores.
 */
public enum OrdenPublico {

    RECIENTES("recientes", "publicado_el DESC, proyecto.code DESC"),
    ANTIGUOS("antiguos", "publicado_el ASC, proyecto.code ASC"),
    TITULO("titulo", "proyecto.title ASC, proyecto.code ASC");

    private static final Map<String, OrdenPublico> POR_CLAVE;

    static {
        Map<String, OrdenPublico> porClave = new HashMap<>();
        for (OrdenPublico orden : values()) {
            porClave.put(orden.clave, orden);
        }
        POR_CLAVE = Map.copyOf(porClave);
    }

    private final String clave;
    private final String clausulaSql;

    OrdenPublico(String clave, String clausulaSql) {
        this.clave = clave;
        this.clausulaSql = clausulaSql;
    }

    public String clausulaSql() {
        return clausulaSql;
    }

    /** Lo que no esté en la lista cae al orden por defecto, no revienta. */
    public static OrdenPublico desdeClave(String valor) {
        if (valor == null) {
            return RECIENTES;
        }
        return POR_CLAVE.getOrDefault(valor.strip().toLowerCase(), RECIENTES);
    }
}
