package com.ideario.banco.project.domain;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Ciclo de vida de un proyecto y única definición de las transiciones válidas.
 *
 * <p>Concentrar aquí la máquina de estados evita que la regla se disperse en
 * condicionales por los servicios y controladores: cualquier capa que necesite
 * decidir si un cambio es legítimo pregunta a este enum.
 */
public enum ProjectStatus {

    BORRADOR("borrador"),
    ENVIADO("enviado"),
    EN_REVISION("en_revision"),
    DEVUELTO("devuelto"),
    APROBADO("aprobado"),
    RECHAZADO("rechazado"),
    PUBLICADO("publicado"),
    ARCHIVADO("archivado");

    /** Quién está autorizado a ejecutar una transición (RN-005). */
    public enum Actor {
        AUTOR,
        ADMINISTRADOR,
        /** Propietario del software; puede además revertir decisiones (bloque 1.F). */
        NIVEL_SUPERIOR;

        /**
         * Jerarquía: quien es de nivel superior satisface cualquier requisito de
         * ADMINISTRADOR, porque lo es y algo más.
         *
         * <p>No cubre AUTOR a propósito. Si el nivel superior pudiera actuar
         * como autor podría aprobar sus propios proyectos, y eso rompe la
         * separación de funciones y contamina la auditoría.
         */
        public boolean puedeActuarComo(Actor requerido) {
            return this == requerido
                    || (this == NIVEL_SUPERIOR && requerido == ADMINISTRADOR);
        }
    }

    private static final Map<String, ProjectStatus> POR_VALOR_PERSISTIDO;
    private static final Map<ProjectStatus, Map<ProjectStatus, Actor>> TRANSICIONES;
    private static final Set<ProjectStatus> PENDIENTES_DE_DECISION =
            Collections.unmodifiableSet(EnumSet.of(ENVIADO, EN_REVISION));

    /**
     * Reversiones: deshacer una decisión ya tomada (bloque 1.F).
     *
     * <p>Van en su propia relación y <strong>no</strong> en el mapa de
     * transiciones ordinarias. Una reversión no es un movimiento más del flujo:
     * es la anulación de una decisión firme, exige motivo escrito, solo la puede
     * hacer un nivel superior y tiene que quedar distinguible en la auditoría.
     * Mezclarlas haría que {@code transicionesPermitidas()} dijera que un
     * rechazado «admite» volver a revisión como si fuera parte del curso normal,
     * que es precisamente lo que no es.
     *
     * <p>El destino es {@code EN_REVISION} y no {@code ENVIADO}: el proyecto
     * vuelve a la bandeja marcado como reexaminado, no como uno nuevo que nadie
     * ha visto.
     */
    private static final Map<ProjectStatus, ProjectStatus> REVERSIONES;

    static {
        Map<ProjectStatus, ProjectStatus> reversiones = new EnumMap<>(ProjectStatus.class);
        reversiones.put(APROBADO, EN_REVISION);
        reversiones.put(RECHAZADO, EN_REVISION);
        REVERSIONES = Collections.unmodifiableMap(reversiones);
    }

    static {
        Map<String, ProjectStatus> porValor = new HashMap<>();
        for (ProjectStatus estado : values()) {
            porValor.put(estado.valorPersistido, estado);
        }
        POR_VALOR_PERSISTIDO = Collections.unmodifiableMap(porValor);

        Map<ProjectStatus, Map<ProjectStatus, Actor>> transiciones = new EnumMap<>(ProjectStatus.class);
        transiciones.put(BORRADOR, destinos(ENVIADO, Actor.AUTOR));
        transiciones.put(ENVIADO, destinos(
                EN_REVISION, Actor.ADMINISTRADOR,
                DEVUELTO, Actor.ADMINISTRADOR,
                APROBADO, Actor.ADMINISTRADOR,
                RECHAZADO, Actor.ADMINISTRADOR));
        transiciones.put(EN_REVISION, destinos(
                DEVUELTO, Actor.ADMINISTRADOR,
                APROBADO, Actor.ADMINISTRADOR,
                RECHAZADO, Actor.ADMINISTRADOR));
        transiciones.put(DEVUELTO, destinos(ENVIADO, Actor.AUTOR));
        transiciones.put(APROBADO, destinos(PUBLICADO, Actor.ADMINISTRADOR));
        transiciones.put(PUBLICADO, destinos(APROBADO, Actor.ADMINISTRADOR));
        transiciones.put(RECHAZADO, new EnumMap<>(ProjectStatus.class));
        transiciones.put(ARCHIVADO, new EnumMap<>(ProjectStatus.class));

        // Archivar es la eliminación lógica (RN-007) y procede desde cualquier
        // estado salvo el propio archivado.
        for (ProjectStatus estado : values()) {
            if (estado != ARCHIVADO) {
                transiciones.get(estado).put(ARCHIVADO, Actor.ADMINISTRADOR);
            }
        }

        Map<ProjectStatus, Map<ProjectStatus, Actor>> inmutable = new EnumMap<>(ProjectStatus.class);
        transiciones.forEach((origen, destinos) -> inmutable.put(origen, Collections.unmodifiableMap(destinos)));
        TRANSICIONES = Collections.unmodifiableMap(inmutable);
    }

    private final String valorPersistido;

    ProjectStatus(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    /** Valor almacenado en {@code projects.status}, restringido por CHECK. */
    public String valorPersistido() {
        return valorPersistido;
    }

    public static ProjectStatus desdeValorPersistido(String valor) {
        ProjectStatus estado = POR_VALOR_PERSISTIDO.get(valor);
        if (estado == null) {
            throw new IllegalArgumentException("Estado de proyecto desconocido: " + valor);
        }
        return estado;
    }

    public boolean permiteTransicionA(ProjectStatus destino) {
        return TRANSICIONES.get(this).containsKey(destino);
    }

    /** Actor autorizado, vacío si la transición no existe. */
    public Optional<Actor> actorAutorizadoPara(ProjectStatus destino) {
        return Optional.ofNullable(TRANSICIONES.get(this).get(destino));
    }

    public Set<ProjectStatus> transicionesPermitidas() {
        return TRANSICIONES.get(this).keySet();
    }

    /** RN-004: solo el borrador y el devuelto admiten edición del autor. */
    public boolean admiteEdicionDelAutor() {
        return this == BORRADOR || this == DEVUELTO;
    }

    /**
     * RN-007: un autor puede archivar sus propios borradores o propuestas
     * devueltas para liberar cupo o retirar trabajo que no continuará. Un
     * proyecto ya enviado o decidido solo lo archiva un administrador.
     */
    public boolean puedeArchivarsePorAutor() {
        return this == BORRADOR || this == DEVUELTO;
    }

    /** RN-006: único estado con exposición en el repositorio público. */
    public boolean esVisibleEnRepositorioPublico() {
        return this == PUBLICADO;
    }

    /**
     * RN-012: el proyecto está en la bandeja del administrador esperando una
     * decisión. Es lo que cuenta contra el tope de propuestas simultáneas de un
     * autor; un devuelto no cuenta, porque la pelota la tiene él.
     */
    public boolean esPendienteDeDecision() {
        return this == ENVIADO || this == EN_REVISION;
    }

    /** Conjunto de estados pendientes, para consultarlo en una sola query. */
    public static Set<ProjectStatus> pendientesDeDecision() {
        return PENDIENTES_DE_DECISION;
    }

    /** Si desde este estado hay una decisión firme que un nivel superior pueda deshacer. */
    public boolean admiteReversion() {
        return REVERSIONES.containsKey(this);
    }

    /** Estado al que vuelve el proyecto al revertirse; vacío si no hay qué revertir. */
    public Optional<ProjectStatus> destinoDeReversion() {
        return Optional.ofNullable(REVERSIONES.get(this));
    }

    public boolean esTerminal() {
        return transicionesPermitidas().isEmpty();
    }

    private static Map<ProjectStatus, Actor> destinos(ProjectStatus destino, Actor actor) {
        Map<ProjectStatus, Actor> mapa = new EnumMap<>(ProjectStatus.class);
        mapa.put(destino, actor);
        return mapa;
    }

    private static Map<ProjectStatus, Actor> destinos(
            ProjectStatus destino1, Actor actor1,
            ProjectStatus destino2, Actor actor2,
            ProjectStatus destino3, Actor actor3) {
        Map<ProjectStatus, Actor> mapa = destinos(destino1, actor1);
        mapa.put(destino2, actor2);
        mapa.put(destino3, actor3);
        return mapa;
    }

    private static Map<ProjectStatus, Actor> destinos(
            ProjectStatus destino1, Actor actor1,
            ProjectStatus destino2, Actor actor2,
            ProjectStatus destino3, Actor actor3,
            ProjectStatus destino4, Actor actor4) {
        Map<ProjectStatus, Actor> mapa = destinos(destino1, actor1, destino2, actor2, destino3, actor3);
        mapa.put(destino4, actor4);
        return mapa;
    }
}
