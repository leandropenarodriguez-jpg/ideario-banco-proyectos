package com.ideario.banco.project.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Registro inmutable de una transición (RN-008). Documenta lo que ocurrió: la
 * legalidad de la transición la garantiza {@link ProjectEntity#cambiarEstado}
 * antes de llegar aquí, no este registro.
 */
@Entity
@Table(name = "project_status_history")
public class ProjectStatusHistoryEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "changed_by", nullable = false)
    private Long changedBy;

    @Convert(converter = ProjectStatusConverter.class)
    @Column(name = "previous_status", length = 20)
    private ProjectStatus previousStatus;

    @Convert(converter = ProjectStatusConverter.class)
    @Column(name = "new_status", nullable = false, length = 20)
    private ProjectStatus newStatus;

    /**
     * Autor de la decisión que esta fila deshace. No nulo solo en una reversión:
     * es lo que la distingue de un movimiento normal en la auditoría.
     */
    @Column(name = "reverted_decision_by")
    private Long revertedDecisionBy;

    @Column(name = "reversion_reason", columnDefinition = "text")
    private String reversionReason;

    /**
     * Si el movimiento lo hizo la máquina. {@code changedBy} sigue apuntando a
     * la persona que lanzó el análisis —la columna no admite nulos y alguien
     * autorizó que esto ocurriera—, así que sin esta marca el historial contaría
     * que revisó a mano un proyecto que no llegó a abrir.
     */
    @Column(nullable = false)
    private boolean automated;

    /**
     * Si quien movió el proyecto es su propio autor. Solo el administrador de
     * nivel superior llega a marcarla; al resto se le responde 403 antes.
     */
    @Column(name = "self_reviewed", nullable = false)
    private boolean selfReviewed;

    protected ProjectStatusHistoryEntity() {
    }

    private ProjectStatusHistoryEntity(
            Long projectId, Long changedBy, ProjectStatus previousStatus, ProjectStatus newStatus) {
        this.projectId = projectId;
        this.changedBy = changedBy;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
    }

    /** {@code previousStatus} nulo solo en la creación del borrador. */
    public static ProjectStatusHistoryEntity registrar(
            Long projectId, Long changedBy, ProjectStatus previousStatus, ProjectStatus newStatus) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(changedBy, "changedBy");
        Objects.requireNonNull(newStatus, "newStatus");
        if (newStatus == previousStatus) {
            throw new IllegalArgumentException("Una transición exige un estado distinto al anterior");
        }
        return new ProjectStatusHistoryEntity(projectId, changedBy, previousStatus, newStatus);
    }

    /**
     * Fila de una reversión: además de la transición, deja constancia de quién
     * había decidido y por qué se deshace.
     *
     * @param autorDeLaDecision quien tomó la decisión que ahora se revierte
     * @param motivo            explicación escrita, obligatoria
     */
    public static ProjectStatusHistoryEntity registrarReversion(
            Long projectId, Long changedBy, ProjectStatus previousStatus,
            ProjectStatus newStatus, Long autorDeLaDecision, String motivo) {

        Objects.requireNonNull(autorDeLaDecision, "autorDeLaDecision");
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("Una reversión exige un motivo escrito");
        }
        ProjectStatusHistoryEntity fila =
                registrar(projectId, changedBy, previousStatus, newStatus);
        fila.revertedDecisionBy = autorDeLaDecision;
        fila.reversionReason = motivo.strip();
        return fila;
    }

    /** Fila de un movimiento decidido por el análisis. */
    public static ProjectStatusHistoryEntity registrarAutomatica(
            Long projectId, Long changedBy, ProjectStatus previousStatus, ProjectStatus newStatus) {

        ProjectStatusHistoryEntity fila =
                registrar(projectId, changedBy, previousStatus, newStatus);
        fila.automated = true;
        return fila;
    }

    /**
     * Deja constancia de que quien movió el proyecto es su autor. Ortogonal a
     * {@code automated}: un nivel superior puede lanzar el análisis sobre su
     * propio proyecto y entonces las dos marcas son ciertas a la vez.
     */
    public ProjectStatusHistoryEntity comoAutorrevision() {
        this.selfReviewed = true;
        return this;
    }

    public boolean esAutorrevision() {
        return selfReviewed;
    }

    public boolean esAutomatica() {
        return automated;
    }

    /** Una fila con autor de decisión revertida es, por definición, una reversión. */
    public boolean esReversion() {
        return revertedDecisionBy != null;
    }

    public Long getRevertedDecisionBy() {
        return revertedDecisionBy;
    }

    public String getReversionReason() {
        return reversionReason;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getChangedBy() {
        return changedBy;
    }

    public ProjectStatus getPreviousStatus() {
        return previousStatus;
    }

    public ProjectStatus getNewStatus() {
        return newStatus;
    }

    @Override
    public String toString() {
        return "ProjectStatusHistoryEntity{id=" + id + ", projectId=" + projectId
                + ", " + previousStatus + " -> " + newStatus + "}";
    }
}
