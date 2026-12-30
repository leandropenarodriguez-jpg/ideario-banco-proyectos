package com.ideario.banco.project.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Vínculo autor–proyecto. Todo autor referencia un usuario registrado; la
 * unicidad del autor principal la garantiza el índice parcial
 * {@code uk_project_authors_one_principal}.
 */
@Entity
@Table(name = "project_authors")
public class ProjectAuthorEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "author_name", nullable = false, length = 255)
    private String authorName;

    @Column(name = "is_principal", nullable = false)
    private boolean principal;

    protected ProjectAuthorEntity() {
    }

    private ProjectAuthorEntity(Long projectId, Long userId, String authorName, boolean principal) {
        this.projectId = projectId;
        this.userId = userId;
        this.authorName = authorName;
        this.principal = principal;
    }

    public static ProjectAuthorEntity vincular(Long projectId, Long userId, String authorName, boolean principal) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(userId, "userId");
        if (authorName == null || authorName.isBlank()) {
            throw new IllegalArgumentException("El autor exige un nombre");
        }
        return new ProjectAuthorEntity(projectId, userId, authorName.strip(), principal);
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public boolean isPrincipal() {
        return principal;
    }

    @Override
    public String toString() {
        return "ProjectAuthorEntity{id=" + id + ", projectId=" + projectId + ", principal=" + principal + "}";
    }
}
