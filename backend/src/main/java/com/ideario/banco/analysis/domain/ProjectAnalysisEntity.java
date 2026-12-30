package com.ideario.banco.analysis.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Un análisis de un proyecto, con su resultado y su coste.
 *
 * <p>La edición del administrador vive en {@code editedJson}, <strong>junto</strong>
 * al original y no encima: hay que poder comparar qué dijo la máquina con qué
 * dijo la persona. Es lo único que permite medir si el modelo mejora y lo único
 * que permite justificar una decisión meses después.
 */
@Entity
@Table(name = "project_analyses")
public class ProjectAnalysisEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Convert(converter = EstadoDelAnalisisConverter.class)
    @Column(nullable = false, length = 50)
    private EstadoDelAnalisis status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_json")
    private String resultJson;

    @Column(length = 100)
    private String model;

    @Column(name = "prompt_version", length = 40)
    private String promptVersion;

    @Column(name = "model_version", length = 100)
    private String modelVersion;

    @Column(name = "input_units")
    private Integer inputUnits;

    @Column(name = "output_units")
    private Integer outputUnits;

    @Column(name = "duration_ms")
    private Integer durationMs;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    /**
     * Por dónde va el análisis dentro de {@code EN_PROCESO}.
     *
     * <p>No participa en la máquina de estados: {@code status} decide qué se
     * puede hacer con el análisis y esto solo cuenta el trabajo. Nulo mientras no
     * ha arrancado y una vez terminado.
     */
    @Convert(converter = FaseDelAnalisisConverter.class)
    @Column(name = "current_phase", length = 20)
    private FaseDelAnalisis currentPhase;

    @Column(name = "phase_total")
    private Integer phaseTotal;

    @Column(name = "phase_done")
    private Integer phaseDone;

    /**
     * Última señal de vida del proceso que lo ejecuta.
     *
     * <p>Se mide contra esto y no contra {@code startedAt} porque un análisis
     * puede tardar diez minutos legítimamente: lo que distingue «trabajando» de
     * «abandonado» no es cuánto lleva, sino cuándo dio señales por última vez.
     */
    @Column(name = "last_heartbeat_at")
    private Instant lastHeartbeatAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "edited_json")
    private String editedJson;

    @Column(name = "edited_by")
    private Long editedBy;

    @Column(name = "edited_at")
    private Instant editedAt;

    protected ProjectAnalysisEntity() {
    }

    private ProjectAnalysisEntity(Long projectId) {
        this.projectId = projectId;
        this.status = EstadoDelAnalisis.PENDIENTE;
    }

    public static ProjectAnalysisEntity encolar(Long proyectoId) {
        return new ProjectAnalysisEntity(Objects.requireNonNull(proyectoId, "proyectoId"));
    }

    public void empezar() {
        this.status = EstadoDelAnalisis.EN_PROCESO;
        this.startedAt = Instant.now();
        this.lastHeartbeatAt = this.startedAt;
    }

    /**
     * Entra en una fase nueva y reinicia su contador.
     *
     * <p>Solo tiene sentido sobre un análisis en curso: anunciar una fase de uno
     * que ya terminó dejaría en pantalla un progreso que no avanza nunca.
     *
     * @param total cuántas unidades tiene la fase; cero es válido —un proyecto
     *              sin adjuntos no tiene nada que extraer— y significa que la
     *              fase está completa en cuanto empieza
     * @throws IllegalStateException    si el análisis no está en proceso
     * @throws IllegalArgumentException si el total es negativo
     */
    public void avanzarFase(FaseDelAnalisis fase, int total) {
        Objects.requireNonNull(fase, "fase");
        exigirEnProceso("cambiar de fase");
        if (total < 0) {
            throw new IllegalArgumentException("Una fase no puede tener " + total + " unidades");
        }
        this.currentPhase = fase;
        this.phaseTotal = total;
        this.phaseDone = 0;
        this.lastHeartbeatAt = Instant.now();
    }

    /**
     * Anota cuántas unidades de la fase actual van hechas, y late.
     *
     * <p>Es absoluto y no incremental a propósito: quien lo llama sabe por qué
     * documento o bloque va, y un contador incremental se descuadraría en cuanto
     * un reintento repitiera una unidad.
     *
     * @throws IllegalStateException    si no hay fase en curso
     * @throws IllegalArgumentException si el progreso no cabe en la fase
     */
    public void registrarProgreso(int hecho) {
        exigirEnProceso("registrar progreso");
        if (currentPhase == null || phaseTotal == null) {
            throw new IllegalStateException(
                    "No hay ninguna fase en curso sobre la que registrar progreso");
        }
        if (hecho < 0 || hecho > phaseTotal) {
            throw new IllegalArgumentException(
                    "Progreso fuera de la fase: " + hecho + " de " + phaseTotal);
        }
        this.phaseDone = hecho;
        this.lastHeartbeatAt = Instant.now();
    }

    /**
     * Si este análisis lleva demasiado sin dar señales de vida.
     *
     * <p>Un análisis <strong>sin latido</strong> también cuenta como colgado: es
     * el que arrancó con una versión anterior a este bloque, o el que murió entre
     * {@code empezar()} y el primer avance.
     */
    public boolean estaColgado(Instant ahora, Duration umbral) {
        Objects.requireNonNull(ahora, "ahora");
        Objects.requireNonNull(umbral, "umbral");
        if (status != EstadoDelAnalisis.EN_PROCESO) {
            return false;
        }
        Instant referencia = lastHeartbeatAt != null ? lastHeartbeatAt : startedAt;
        return referencia == null || referencia.isBefore(ahora.minus(umbral));
    }

    /**
     * Al terminar se borra la fase: conservarla dejaría en la respuesta un
     * «evaluación, 7 de 12» junto a un análisis completado, y quien lo leyera
     * no sabría cuál de los dos datos creer.
     */
    private void cerrarFase() {
        this.currentPhase = null;
        this.phaseTotal = null;
        this.phaseDone = null;
    }

    private void exigirEnProceso(String accion) {
        if (status != EstadoDelAnalisis.EN_PROCESO) {
            throw new IllegalStateException(
                    "No se puede " + accion + " en un análisis en estado " + status);
        }
    }

    /** Solo se completa con un resultado entero y ya verificado. */
    public void completar(
            String resultadoJson, String modelo, String versionDelPrompt,
            int unidadesEntrada, int unidadesSalida, long duracionMs) {

        this.status = EstadoDelAnalisis.COMPLETADO;
        this.resultJson = Objects.requireNonNull(resultadoJson, "resultadoJson");
        this.model = modelo;
        this.modelVersion = modelo;
        this.promptVersion = versionDelPrompt;
        this.inputUnits = unidadesEntrada;
        this.outputUnits = unidadesSalida;
        this.durationMs = (int) Math.min(duracionMs, Integer.MAX_VALUE);
        this.finishedAt = Instant.now();
        cerrarFase();
    }

    /**
     * El motivo es obligatorio y la base lo exige: sin él no se puede saber si
     * falló el proveedor, el esquema o el documento.
     */
    public void fallar(String motivo) {
        this.status = EstadoDelAnalisis.FALLIDO;
        this.failureReason = motivo == null || motivo.isBlank()
                ? "Sin motivo registrado" : motivo;
        this.finishedAt = Instant.now();
        cerrarFase();
        // Un análisis fallido no conserva resultado: no hay medias tintas.
        this.resultJson = null;
    }

    public void descartar() {
        this.status = EstadoDelAnalisis.DESCARTADO;
        this.finishedAt = Instant.now();
        cerrarFase();
    }

    /** La edición no toca {@code resultJson}; el original queda recuperable. */
    public void editar(String edicionJson, Long administradorId) {
        this.editedJson = Objects.requireNonNull(edicionJson, "edicionJson");
        this.editedBy = Objects.requireNonNull(administradorId, "administradorId");
        this.editedAt = Instant.now();
    }

    public boolean estaEditado() {
        return editedJson != null;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public EstadoDelAnalisis getStatus() {
        return status;
    }

    public String getResultJson() {
        return resultJson;
    }

    public String getEditedJson() {
        return editedJson;
    }

    public Long getEditedBy() {
        return editedBy;
    }

    public Instant getEditedAt() {
        return editedAt;
    }

    public String getModel() {
        return model;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public Integer getInputUnits() {
        return inputUnits;
    }

    public Integer getOutputUnits() {
        return outputUnits;
    }

    public Integer getDurationMs() {
        return durationMs;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public FaseDelAnalisis getCurrentPhase() {
        return currentPhase;
    }

    public Integer getPhaseTotal() {
        return phaseTotal;
    }

    public Integer getPhaseDone() {
        return phaseDone;
    }

    public Instant getLastHeartbeatAt() {
        return lastHeartbeatAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    /** Sin el resultado: lleva contenido del proyecto, que es dato del usuario. */
    @Override
    public String toString() {
        return "ProjectAnalysisEntity{id=" + id + ", projectId=" + projectId
                + ", status=" + status + "}";
    }
}
