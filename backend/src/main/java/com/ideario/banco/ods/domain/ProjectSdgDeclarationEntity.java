package com.ideario.banco.ods.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** Una versión inmutable de la declaración; solo puede cerrarse al reemplazarla. */
@Entity
@Table(name = "project_sdg_declarations")
public class ProjectSdgDeclarationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private int version;

    @Column(name = "declared_by", nullable = false)
    private Long declaredBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "superseded_at")
    private Instant supersededAt;

    protected ProjectSdgDeclarationEntity() {
    }

    private ProjectSdgDeclarationEntity(Long projectId, int version, Long declaredBy) {
        this.projectId = projectId;
        this.version = version;
        this.declaredBy = declaredBy;
        this.createdAt = Instant.now();
    }

    public static ProjectSdgDeclarationEntity crear(Long projectId, int version, Long declaredBy) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(declaredBy, "declaredBy");
        if (version < 1) {
            throw new IllegalArgumentException("La versión de la declaración debe ser positiva");
        }
        return new ProjectSdgDeclarationEntity(projectId, version, declaredBy);
    }

    public void reemplazar() {
        if (supersededAt != null) {
            throw new IllegalStateException("La declaración ya había sido reemplazada");
        }
        supersededAt = Instant.now();
    }

    public boolean estaVigente() {
        return supersededAt == null;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public int getVersion() {
        return version;
    }

    public Long getDeclaredBy() {
        return declaredBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSupersededAt() {
        return supersededAt;
    }
}
