package com.ideario.banco.project.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "projects")
public class ProjectEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(length = 255)
    private String title;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "project_type_id")
    private Long projectTypeId;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(name = "municipality_id")
    private Long municipalityId;

    /**
     * Grupo académico de origen. No entra en {@link FichaProyecto} porque no es
     * contenido de la ficha: es su procedencia y tiene una regla propia de cambio.
     */
    @Column(name = "group_id")
    private Long groupId;

    /**
     * Profesor tutor/revisor asignado por el estudiante. Nulo para borradores
     * sin tutor elegido o proyectos creados directamente por un profesor/admin.
     */
    @Column(name = "tutor_id")
    private Long tutorId;

    @Convert(converter = ProjectStatusConverter.class)
    @Column(nullable = false, length = 20)
    private ProjectStatus status = ProjectStatus.BORRADOR;

    /**
     * Dónde dejó el autor el formulario. Va en la fila del proyecto y no en la
     * sesión: el borrador es de la cuenta, no del navegador desde el que se
     * escribió, y tiene que abrirse igual desde cualquier sitio.
     *
     * <p>No es un estado. Está al lado de {@code status} pero no participa en la
     * máquina de estados ni en ningún permiso; lo único que hace es evitar que
     * quien vuelve tenga que buscar por dónde iba.
     */
    @Convert(converter = PasoDeBorradorConverter.class)
    @Column(name = "draft_step", nullable = false, length = 20)
    private PasoDeBorrador draftStep = PasoDeBorrador.primero();

    @Column(columnDefinition = "text")
    private String summary;

    @Column(name = "problem_statement", columnDefinition = "text")
    private String problemStatement;

    @Column(columnDefinition = "text")
    private String justification;

    @Column(name = "general_objective", columnDefinition = "text")
    private String generalObjective;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "specific_objectives", columnDefinition = "text[]")
    private List<String> specificObjectives;

    @Column(columnDefinition = "text")
    private String methodology;

    @Column(columnDefinition = "text")
    private String impact;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]")
    private List<String> keywords;

    private Short year;

    @Column(name = "community_name", length = 200)
    private String communityName;

    @Column(name = "community_ally", length = 200)
    private String communityAlly;

    @Column(name = "beneficiaries_count")
    private Integer beneficiariesCount;

    @Column(name = "academic_period", length = 20)
    private String academicPeriod;

    @Column(columnDefinition = "text")
    private String coauthors;

    /**
     * Nulo solo para el legado que todavía no ha declarado la cadena de valor.
     * La fecha la fija el módulo de cadena al guardar el primer contenido y no
     * se vuelve a mover: distingue procedencia, no es otra marca de auditoría.
     */
    @Column(name = "value_chain_declared_at")
    private Instant valueChainDeclaredAt;

    @jakarta.persistence.OneToMany(mappedBy = "project", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    private List<ProjectLocationEntity> locations = new ArrayList<>();

    /**
     * Los proyectos anteriores a V15 pueden seguir su curso sin una
     * clasificación inventada. Los nuevos y todo legado devuelto sí la exigen.
     */
    @Column(name = "sdg_declaration_required", nullable = false)
    private boolean sdgDeclarationRequired;

    protected ProjectEntity() {
    }

    private ProjectEntity(String code, Long ownerId) {
        this.code = code;
        this.ownerId = ownerId;
        this.status = ProjectStatus.BORRADOR;
        this.draftStep = PasoDeBorrador.primero();
        this.sdgDeclarationRequired = false;
    }

    /**
     * Todo proyecto nace como borrador de su dueño (UC-02). El código lo
     * genera el servicio con la secuencia por año; aquí solo se exige que
     * exista.
     */
    public static ProjectEntity crearBorrador(String code, Long ownerId) {
        Objects.requireNonNull(ownerId, "ownerId");
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("El proyecto exige un código");
        }
        return new ProjectEntity(code.strip(), ownerId);
    }

    /**
     * Reemplaza el contenido editable de la ficha. Valida propiedad y estado
     * en el dominio (RN-003, RN-004): aunque un servicio futuro olvide la
     * comprobación, la entidad no acepta la edición.
     *
     * @throws IllegalStateException si el usuario no es el dueño o el estado
     *                               no admite edición
     */
    public void actualizarFicha(FichaProyecto ficha, Long usuarioId) {
        Objects.requireNonNull(ficha, "ficha");
        if (!esEditablePor(usuarioId)) {
            throw new IllegalStateException(
                    "RN-003/RN-004: el proyecto no es editable por este usuario en estado " + status);
        }
        this.title = ficha.title();
        this.categoryId = ficha.categoryId();
        this.projectTypeId = ficha.projectTypeId();
        this.municipalityId = ficha.municipalityId();
        this.summary = ficha.summary();
        this.problemStatement = ficha.problemStatement();
        this.justification = ficha.justification();
        this.generalObjective = ficha.generalObjective();
        this.specificObjectives = ficha.specificObjectives();
        this.methodology = ficha.methodology();
        this.impact = ficha.impact();
        this.keywords = ficha.keywords();
        this.year = ficha.year();
        this.communityName = ficha.communityName();
        this.communityAlly = ficha.communityAlly();
        this.beneficiariesCount = ficha.beneficiariesCount();
        this.academicPeriod = ficha.academicPeriod();
        this.coauthors = ficha.coauthors();
    }

    public List<ProjectLocationEntity> getLocations() {
        return java.util.Collections.unmodifiableList(locations);
    }

    public void addLocation(ProjectLocationEntity location) {
        this.locations.add(location);
    }

    public void removeLocation(ProjectLocationEntity location) {
        this.locations.remove(location);
    }

    /**
     * Reemplaza en bloque los lugares donde se aplica el proyecto.
     *
     * <p>Se sustituye la lista entera en vez de casar altas, bajas y cambios una
     * a una porque el cliente manda el conjunto que quiere dejar, no un parche.
     * Casarlas exigiría un identificador estable por ubicación viajando al
     * navegador y volviendo, y con él la posibilidad de que alguien mande el de
     * otro proyecto: reemplazar no tiene esa superficie.
     *
     * <p>Pasar {@code null} <strong>no vacía la lista</strong>: significa que
     * este guardado no habla de ubicaciones. Es la misma regla del paso del
     * borrador, y existe para que un cliente que no conozca el campo no le borre
     * a nadie su cobertura territorial. Para dejar un proyecto sin lugares se
     * manda la lista vacía, que sí es una declaración.
     *
     * <p>Un municipio repetido se descarta quedándose con el primero: dos filas
     * del mismo par proyecto-municipio violan el índice único de la V26, y el
     * error de base saldría como un 500 sin explicar nada.
     *
     * <p><strong>Las filas que siguen ahí se actualizan, no se recrean.</strong>
     * Vaciar la colección y añadir filas nuevas para el mismo municipio le pide
     * a Hibernate un DELETE y un INSERT para la misma clave (project_id,
     * municipality_id) en el mismo flush, y el orden con el que Hibernate vacía
     * la cola —inserciones antes que bajas— ejecuta el INSERT primero: revienta
     * el índice único de la V26 en cuanto alguien guarda dos veces la misma
     * ubicación, que es el caso normal de "sitúa el punto y corrígelo". Se
     * reutiliza la fila existente cuando el municipio se mantiene entre un
     * guardado y el siguiente, así el flush ve un UPDATE y no compite por esa
     * clave; solo se borra la fila de un municipio que de verdad desapareció de
     * la lista.
     */
    public void reemplazarUbicaciones(List<UbicacionDeProyecto> ubicaciones, Long usuarioId) {
        if (ubicaciones == null) {
            return;
        }
        if (!esEditablePor(usuarioId)) {
            throw new IllegalStateException(
                    "RN-003/RN-004: el proyecto no es editable por este usuario en estado " + status);
        }

        java.util.Map<Long, ProjectLocationEntity> existentesPorMunicipio = new java.util.HashMap<>();
        for (ProjectLocationEntity fila : this.locations) {
            existentesPorMunicipio.put(fila.getMunicipalityId(), fila);
        }

        List<ProjectLocationEntity> resultado = new ArrayList<>();
        java.util.Set<Long> municipiosPuestos = new java.util.LinkedHashSet<>();
        for (UbicacionDeProyecto ubicacion : ubicaciones) {
            if (!municipiosPuestos.add(ubicacion.municipioId())) {
                continue;
            }
            ProjectLocationEntity fila = existentesPorMunicipio.get(ubicacion.municipioId());
            if (fila == null) {
                fila = new ProjectLocationEntity(this, ubicacion.municipioId());
            }
            fila.setPopulatedCenter(ubicacion.centroPoblado());
            fila.setReservation(ubicacion.resguardo());
            fila.setAffectedPopulation(ubicacion.poblacionAfectada());
            fila.setTargetPopulation(ubicacion.poblacionObjetivo());
            fila.situarEn(ubicacion.latitud(), ubicacion.longitud());
            resultado.add(fila);
        }

        this.locations.clear();
        this.locations.addAll(resultado);
    }

    /**
     * Anota por dónde iba el autor. Comprueba dueño y estado con la misma regla
     * que la ficha (RN-003, RN-004) aunque el dato no sea contenido: si el
     * proyecto ya salió de sus manos, tampoco puede mover el marcador de una
     * ficha que ya no le pertenece editar.
     *
     * <p>Nulo es «el cliente no ha dicho nada», y entonces no se toca lo
     * guardado. Es lo que hace que un consumidor viejo, que no conoce el campo,
     * no borre el marcador de un borrador en cada guardado.
     *
     * @throws IllegalStateException si el usuario no es el dueño o el estado no
     *                               admite edición
     */
    public void marcarPaso(PasoDeBorrador paso, Long usuarioId) {
        if (paso == null) {
            return;
        }
        if (!esEditablePor(usuarioId)) {
            throw new IllegalStateException(
                    "RN-003/RN-004: el paso no es editable por este usuario en estado " + status);
        }
        this.draftStep = paso;
    }

    /**
     * Aplica un cambio de estado validando la máquina de estados y el actor
     * autorizado. Es el único camino para modificar {@code status}: mantenerlo
     * privado impide que un servicio salte una transición ilegal.
     *
     * @throws IllegalStateException    si la transición no existe (RN-004, RN-005)
     * @throws IllegalArgumentException si el actor no está autorizado (RN-005)
     */
    public void cambiarEstado(ProjectStatus destino, ProjectStatus.Actor actor) {
        Objects.requireNonNull(destino, "destino");
        Objects.requireNonNull(actor, "actor");

        ProjectStatus.Actor autorizado = status.actorAutorizadoPara(destino)
                .orElseThrow(() -> new IllegalStateException(
                        "Transición no permitida: " + status + " → " + destino));

        // Jerarquía, no igualdad: un nivel superior satisface lo que exige un
        // ADMINISTRADOR. Comparar por identidad le negaría transiciones que
        // cualquier administrador sí puede hacer.
        if (!actor.puedeActuarComo(autorizado)) {
            throw new IllegalArgumentException(
                    "La transición " + status + " → " + destino + " requiere " + autorizado);
        }
        this.status = destino;
        if (destino == ProjectStatus.DEVUELTO) {
            this.sdgDeclarationRequired = false;
        }
    }

    /**
     * Archivado lógico iniciado por el autor sobre su borrador o proyecto
     * devuelto (RN-003, RN-007). Va separado de {@link #cambiarEstado} porque el
     * archivado general desde cualquier estado sigue reservado al administrador.
     *
     * @throws IllegalStateException si quien llama no es el dueño o el estado
     *                               ya está bajo control del administrador
     */
    public void archivarPorAutor(Long usuarioId) {
        Objects.requireNonNull(usuarioId, "usuarioId");
        if (!ownerId.equals(usuarioId) || !status.puedeArchivarsePorAutor()) {
            throw new IllegalStateException(
                    "RN-003/RN-007: el autor solo puede archivar sus proyectos en borrador o devuelto");
        }
        this.status = ProjectStatus.ARCHIVADO;
    }

    /**
     * Deshace una decisión firme y devuelve el proyecto a revisión (bloque 1.F).
     *
     * <p>Es un camino aparte de {@link #cambiarEstado} a propósito: revertir no
     * es un movimiento más del flujo, sino la anulación de una decisión ya
     * tomada. Separarlo impide que una reversión se cuele por el camino de una
     * transición ordinaria y acabe indistinguible en la auditoría.
     *
     * @throws IllegalArgumentException si el actor no es de nivel superior
     * @throws IllegalStateException    si el estado no tiene decisión que deshacer
     */
    public void revertirDecision(ProjectStatus.Actor actor) {
        Objects.requireNonNull(actor, "actor");
        if (actor != ProjectStatus.Actor.NIVEL_SUPERIOR) {
            throw new IllegalArgumentException(
                    "Revertir una decisión requiere " + ProjectStatus.Actor.NIVEL_SUPERIOR);
        }
        this.status = status.destinoDeReversion().orElseThrow(() -> new IllegalStateException(
                "Un proyecto en estado " + status + " no tiene ninguna decisión que revertir"));
    }

    /**
     * Ancla el proyecto en su grupo académico, del que se deducen asignatura,
     * facultad y universidad.
     *
     * <p>Este es solo el alta inicial. Una corrección posterior pasa por
     * {@link #cambiarGrupo(Long, Long)}, que vuelve a comprobar dueño y estado.
     *
     * @throws IllegalStateException si ya está anclado o si el estado no es borrador
     */
    public void anclarEnGrupo(Long groupId) {
        Objects.requireNonNull(groupId, "groupId");
        if (this.groupId != null) {
            throw new IllegalStateException("El proyecto ya está anclado al grupo " + this.groupId);
        }
        if (status != ProjectStatus.BORRADOR) {
            throw new IllegalStateException("Solo un borrador puede anclarse a un grupo");
        }
        this.groupId = groupId;
    }

    /**
     * Corrige la procedencia académica mientras la ficha sigue bajo control de
     * su autor. La revisión conserva así una procedencia estable, pero un error
     * de selección no obliga a abandonar el borrador y crear otro.
     */
    public void cambiarGrupo(Long groupId, Long usuarioId) {
        Objects.requireNonNull(groupId, "groupId");
        if (!esEditablePor(usuarioId)) {
            throw new IllegalStateException(
                    "RN-003/RN-004: el grupo no es editable por este usuario en estado " + status);
        }
        this.groupId = groupId;
    }

    /**
     * Fija el profesor tutor al nacer el borrador. Un autor nunca puede ser su
     * propio tutor: proponer y revisar son funciones distintas.
     */
    public void anclarTutorInicial(Long tutorId) {
        if (tutorId == null) {
            return;
        }
        if (status != ProjectStatus.BORRADOR) {
            throw new IllegalStateException("Solo un borrador puede fijar tutor inicial");
        }
        if (Objects.equals(ownerId, tutorId)) {
            throw new IllegalArgumentException("El autor del proyecto no puede ser su propio tutor");
        }
        this.tutorId = tutorId;
    }

    /** Actualiza el profesor tutor mientras la ficha sigue editable por su autor. */
    public void asignarTutor(Long tutorId, Long usuarioId) {
        Objects.requireNonNull(tutorId, "tutorId");
        if (!esEditablePor(usuarioId)) {
            throw new IllegalStateException(
                    "RN-003/RN-004: el tutor no es editable por este usuario en estado " + status);
        }
        if (Objects.equals(ownerId, tutorId)) {
            throw new IllegalArgumentException("El autor del proyecto no puede ser su propio tutor");
        }
        this.tutorId = tutorId;
    }

    /** Si el usuario indicado es el profesor tutor asignado a este proyecto. */
    public boolean esTutorAsignado(Long usuarioId) {
        return tutorId != null && Objects.equals(tutorId, usuarioId);
    }

    /** RN-003 + RN-004: quién es dueño y si el estado admite edición. */
    public boolean esEditablePor(Long usuarioId) {
        return Objects.equals(ownerId, usuarioId) && status.admiteEdicionDelAutor();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public Long getProjectTypeId() {
        return projectTypeId;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getMunicipalityId() {
        return municipalityId;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Long getTutorId() {
        return tutorId;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public PasoDeBorrador getDraftStep() {
        return draftStep;
    }

    public String getSummary() {
        return summary;
    }

    public String getProblemStatement() {
        return problemStatement;
    }

    public String getJustification() {
        return justification;
    }

    public String getGeneralObjective() {
        return generalObjective;
    }

    public List<String> getSpecificObjectives() {
        return specificObjectives == null ? List.of() : List.copyOf(specificObjectives);
    }

    public String getMethodology() {
        return methodology;
    }

    public String getImpact() {
        return impact;
    }

    public List<String> getKeywords() {
        return keywords == null ? List.of() : List.copyOf(keywords);
    }

    public Short getYear() {
        return year;
    }

    public String getCommunityName() {
        return communityName;
    }

    public String getCommunityAlly() {
        return communityAlly;
    }

    public Integer getBeneficiariesCount() {
        return beneficiariesCount;
    }

    public String getAcademicPeriod() {
        return academicPeriod;
    }

    public String getCoauthors() {
        return coauthors;
    }

    public Instant getValueChainDeclaredAt() {
        return valueChainDeclaredAt;
    }

    public boolean isSdgDeclarationRequired() {
        return sdgDeclarationRequired;
    }

    @Override
    public String toString() {
        return "ProjectEntity{id=" + id + ", code=" + code + ", status=" + status + "}";
    }
}
