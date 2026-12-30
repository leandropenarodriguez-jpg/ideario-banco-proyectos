package com.ideario.banco.ods.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** Resultado inmutable de una contribución dentro de un evento de validación. */
@Entity
@Table(name = "project_sdg_validation_results")
public class ProjectSdgValidationResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "validation_event_id", nullable = false)
    private Long validationEventId;

    @Column(name = "contribution_id", nullable = false)
    private Long contributionId;

    @Column(name = "declaration_id", nullable = false)
    private Long declarationId;

    @Convert(converter = ResultadoDeValidacionOdsConverter.class)
    @Column(nullable = false, length = 12)
    private ResultadoDeValidacionOds result;

    @Column(columnDefinition = "text")
    private String observation;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ProjectSdgValidationResultEntity() {
    }

    private ProjectSdgValidationResultEntity(
            Long validationEventId, Long contributionId, Long declarationId,
            ResultadoDeValidacionOds result, String observation) {
        this.validationEventId = validationEventId;
        this.contributionId = contributionId;
        this.declarationId = declarationId;
        this.result = result;
        this.observation = observation;
        this.createdAt = Instant.now();
    }

    public static ProjectSdgValidationResultEntity registrar(
            Long validationEventId, Long contributionId, Long declarationId,
            ResultadoDeValidacionOds result, String observation) {
        Objects.requireNonNull(validationEventId, "validationEventId");
        Objects.requireNonNull(contributionId, "contributionId");
        Objects.requireNonNull(declarationId, "declarationId");
        Objects.requireNonNull(result, "result");
        String texto = observation == null || observation.isBlank() ? null : observation.strip();
        if (texto != null && texto.length() > 2000) {
            throw new IllegalArgumentException(
                    "La observación ODS admite hasta 2000 caracteres");
        }
        if (result == ResultadoDeValidacionOds.OBJETADA && texto == null) {
            throw new IllegalArgumentException("Una contribución objetada exige una observación");
        }
        return new ProjectSdgValidationResultEntity(
                validationEventId, contributionId, declarationId, result, texto);
    }

    public Long getId() {
        return id;
    }

    public Long getValidationEventId() {
        return validationEventId;
    }

    public Long getContributionId() {
        return contributionId;
    }

    public Long getDeclarationId() {
        return declarationId;
    }

    public ResultadoDeValidacionOds getResult() {
        return result;
    }

    public String getObservation() {
        return observation;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
