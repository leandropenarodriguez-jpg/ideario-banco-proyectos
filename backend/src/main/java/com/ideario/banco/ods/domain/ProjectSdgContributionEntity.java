package com.ideario.banco.ods.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** Asociación inmutable entre una versión declarada y un ODS oficial. */
@Entity
@Table(name = "project_sdg_contributions")
public class ProjectSdgContributionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "declaration_id", nullable = false)
    private Long declarationId;

    @Column(name = "sdg_number", nullable = false)
    private short sdgNumber;

    @Column(nullable = false, columnDefinition = "text")
    private String contribution;

    @Column(name = "primary_contribution", nullable = false)
    private boolean primaryContribution;

    @Column(nullable = false)
    private boolean automated;

    @Column(name = "analysis_id")
    private Long analysisId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProjectSdgContributionEntity() {
    }

    private ProjectSdgContributionEntity(
            Long declarationId, DeclaracionOds.Contribucion contribution) {
        this.declarationId = declarationId;
        this.sdgNumber = contribution.numeroOds();
        this.contribution = contribution.contribucion();
        this.primaryContribution = contribution.principal();
        this.automated = false;
        this.analysisId = null;
        this.createdAt = Instant.now();
    }

    /** El API de autor solo puede crear contribuciones humanas. */
    public static ProjectSdgContributionEntity declarar(
            Long declarationId, DeclaracionOds.Contribucion contribution) {
        Objects.requireNonNull(declarationId, "declarationId");
        Objects.requireNonNull(contribution, "contribution");
        return new ProjectSdgContributionEntity(declarationId, contribution);
    }

    public Long getId() {
        return id;
    }

    public Long getDeclarationId() {
        return declarationId;
    }

    public short getSdgNumber() {
        return sdgNumber;
    }

    public String getContribution() {
        return contribution;
    }

    public boolean isPrimaryContribution() {
        return primaryContribution;
    }

    public boolean isAutomated() {
        return automated;
    }

    public Long getAnalysisId() {
        return analysisId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
