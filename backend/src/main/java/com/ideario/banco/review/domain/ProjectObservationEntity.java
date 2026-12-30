package com.ideario.banco.review.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Observación del administrador sobre un proyecto (RF-015). Es evidencia del
 * proceso: no se edita ni se borra (RN-007, RN-008).
 */
@Entity
@Table(name = "project_observations")
public class ProjectObservationEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    protected ProjectObservationEntity() {
    }

    private ProjectObservationEntity(Long projectId, Long authorId, String content) {
        this.projectId = projectId;
        this.authorId = authorId;
        this.content = content;
    }

    public static ProjectObservationEntity registrar(Long projectId, Long authorId, String content) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(authorId, "authorId");
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Una observación no puede estar vacía");
        }
        return new ProjectObservationEntity(projectId, authorId, content.strip());
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public String getContent() {
        return content;
    }

    @Override
    public String toString() {
        return "ProjectObservationEntity{id=" + id + ", projectId=" + projectId + "}";
    }
}
