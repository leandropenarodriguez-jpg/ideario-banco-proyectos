package com.ideario.banco.ods.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** Cabecera inmutable de una validación humana dentro del flujo existente. */
@Entity
@Table(name = "project_sdg_validation_events")
public class ProjectSdgValidationEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "declaration_id", nullable = false)
    private Long declarationId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "project_review_id")
    private Long projectReviewId;

    @Column(name = "publication_history_id")
    private Long publicationHistoryId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProjectSdgValidationEventEntity() {
    }

    private ProjectSdgValidationEventEntity(
            Long declarationId, Long projectId,
            Long projectReviewId, Long publicationHistoryId) {
        this.declarationId = declarationId;
        this.projectId = projectId;
        this.projectReviewId = projectReviewId;
        this.publicationHistoryId = publicationHistoryId;
        this.createdAt = Instant.now();
    }

    public static ProjectSdgValidationEventEntity duranteRevision(
            Long declarationId, Long projectId, Long projectReviewId) {
        return new ProjectSdgValidationEventEntity(
                Objects.requireNonNull(declarationId, "declarationId"),
                Objects.requireNonNull(projectId, "projectId"),
                Objects.requireNonNull(projectReviewId, "projectReviewId"), null);
    }

    public static ProjectSdgValidationEventEntity durantePublicacion(
            Long declarationId, Long projectId, Long publicationHistoryId) {
        return new ProjectSdgValidationEventEntity(
                Objects.requireNonNull(declarationId, "declarationId"),
                Objects.requireNonNull(projectId, "projectId"), null,
                Objects.requireNonNull(publicationHistoryId, "publicationHistoryId"));
    }

    public Long getId() {
        return id;
    }

    public Long getDeclarationId() {
        return declarationId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getProjectReviewId() {
        return projectReviewId;
    }

    public Long getPublicationHistoryId() {
        return publicationHistoryId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
