package com.ideario.banco.project.domain;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Partición explícita de los proyectos propios que ve cada bandeja del autor.
 *
 * <p>Los conjuntos no se calculan por complemento: si el dominio incorpora un
 * estado, queda fuera de ambas bandejas hasta que se decida conscientemente
 * dónde pertenece. Esa omisión segura evita que una ampliación de la máquina de
 * estados exponga proyectos en una pantalla por accidente.
 */
public enum BandejaDelAutor {

    PROYECTOS("proyectos", EnumSet.of(
            ProjectStatus.ENVIADO,
            ProjectStatus.EN_REVISION,
            ProjectStatus.DEVUELTO,
            ProjectStatus.APROBADO,
            ProjectStatus.RECHAZADO,
            ProjectStatus.PUBLICADO,
            ProjectStatus.ARCHIVADO)),

    BORRADORES("borradores", EnumSet.of(ProjectStatus.BORRADOR));

    private static final Map<String, BandejaDelAutor> POR_VALOR;

    static {
        Map<String, BandejaDelAutor> porValor = new HashMap<>();
        for (BandejaDelAutor bandeja : values()) {
            porValor.put(bandeja.valor, bandeja);
        }
        POR_VALOR = Collections.unmodifiableMap(porValor);
    }

    private final String valor;
    private final Set<ProjectStatus> estados;

    BandejaDelAutor(String valor, Set<ProjectStatus> estados) {
        this.valor = valor;
        this.estados = Collections.unmodifiableSet(EnumSet.copyOf(estados));
    }

    public String valor() {
        return valor;
    }

    /**
     * Traduce únicamente los valores que forman parte del contrato público.
     * Nulos, blancos y desconocidos son inválidos; el valor por defecto lo
     * decide el controlador cuando el parámetro no está presente.
     */
    public static BandejaDelAutor desdeValor(String valor) {
        BandejaDelAutor bandeja = POR_VALOR.get(valor);
        if (bandeja == null) {
            throw new IllegalArgumentException("Bandeja de autor desconocida: " + valor);
        }
        return bandeja;
    }

    public Set<ProjectStatus> estados() {
        return estados;
    }

    /**
     * La bandeja manda sobre el estado pedido. Ausencia de estados conserva
     * toda la bandeja; una intersección imposible conserva el conjunto vacío,
     * que la consulta traduce a cero filas y nunca a «sin filtro».
     */
    public Set<ProjectStatus> estadosEfectivos(Collection<ProjectStatus> solicitados) {
        if (solicitados == null || solicitados.isEmpty()) {
            return estados;
        }
        EnumSet<ProjectStatus> efectivos = EnumSet.copyOf(solicitados);
        efectivos.retainAll(estados);
        return Collections.unmodifiableSet(efectivos);
    }
}
