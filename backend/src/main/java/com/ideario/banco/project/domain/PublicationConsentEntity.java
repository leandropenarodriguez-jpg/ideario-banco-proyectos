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
 * Consentimiento de publicación (RN-006, ficha F). Nace aceptado con la
 * versión del texto que el autor vio: un consentimiento sin versión no es
 * evidencia. Es inmutable; retirar la publicación no lo borra.
 */
@Entity
@Table(name = "publication_consents")
public class PublicationConsentEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false, unique = true)
    private Long projectId;

    @Column(name = "accepted_by", nullable = false)
    private Long acceptedBy;

    @Column(nullable = false)
    private boolean accepted;

    @Column(name = "consent_version", nullable = false, length = 64)
    private String consentVersion;

    protected PublicationConsentEntity() {
    }

    private PublicationConsentEntity(Long projectId, Long acceptedBy, String consentVersion) {
        this.projectId = projectId;
        this.acceptedBy = acceptedBy;
        this.accepted = true;
        this.consentVersion = consentVersion;
    }

    public static PublicationConsentEntity otorgar(Long projectId, Long acceptedBy, String consentVersion) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(acceptedBy, "acceptedBy");
        if (consentVersion == null || consentVersion.isBlank()) {
            throw new IllegalArgumentException("El consentimiento exige la versión del texto aceptado");
        }
        return new PublicationConsentEntity(projectId, acceptedBy, consentVersion.strip());
    }

    /** RN-006: la publicación exige un consentimiento efectivamente aceptado. */
    public boolean habilitaPublicacion() {
        return accepted;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getAcceptedBy() {
        return acceptedBy;
    }

    public boolean isAccepted() {
        return accepted;
    }

    public String getConsentVersion() {
        return consentVersion;
    }

    @Override
    public String toString() {
        return "PublicationConsentEntity{id=" + id + ", projectId=" + projectId
                + ", accepted=" + accepted + ", version=" + consentVersion + "}";
    }
}
