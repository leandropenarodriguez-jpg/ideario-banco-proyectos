package com.ideario.banco.review.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** Decisión administrativa sobre un proyecto (UC-03). Inmutable una vez registrada. */
@Entity
@Table(name = "project_reviews")
public class ProjectReviewEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "reviewer_id", nullable = false)
    private Long reviewerId;

    @Convert(converter = ReviewDecisionConverter.class)
    @Column(nullable = false, length = 20)
    private ReviewDecision decision;

    @Column(name = "reviewed_at", nullable = false)
    private Instant reviewedAt;

    /**
     * Si la decisión la tomó la máquina. Columna propia y no algo que haya que
     * deducir del revisor: en modo automático el revisor sigue siendo la persona
     * que lanzó el análisis, y sin esta marca su nombre aparecería firmando algo
     * que no leyó.
     */
    @Column(nullable = false)
    private boolean automated;

    /** De qué análisis salió. Obligatorio si {@code automated}, y la base lo exige. */
    @Column(name = "analysis_id")
    private Long analysisId;

    /**
     * Si quien decidió es el autor del proyecto. Solo el administrador de nivel
     * superior llega a marcarla: al resto se le responde 403 antes de llegar
     * aquí. No se deduce comparando el revisor con el autor al leer, porque
     * entonces la autorrevisión dejaría de constar el día que el proyecto
     * cambiara de dueño.
     */
    @Column(name = "self_reviewed", nullable = false)
    private boolean selfReviewed;

    @Column(name = "rubric_pertinence")
    private Short rubricPertinence;

    @Column(name = "rubric_methodology")
    private Short rubricMethodology;

    @Column(name = "rubric_evidence")
    private Short rubricEvidence;

    @Column(name = "rubric_documentation")
    private Short rubricDocumentation;

    protected ProjectReviewEntity() {
    }

    private ProjectReviewEntity(Long projectId, Long reviewerId, ReviewDecision decision) {
        this.projectId = projectId;
        this.reviewerId = reviewerId;
        this.decision = decision;
        this.reviewedAt = Instant.now();
    }

    public static ProjectReviewEntity registrar(Long projectId, Long reviewerId, ReviewDecision decision) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(reviewerId, "reviewerId");
        Objects.requireNonNull(decision, "decision");
        return new ProjectReviewEntity(projectId, reviewerId, decision);
    }

    /**
     * Decisión tomada por el análisis. El identificador del análisis es
     * obligatorio: una decisión automática sin el análisis del que salió no se
     * puede revisar, y entonces no se puede defender.
     */
    public static ProjectReviewEntity registrarAutomatica(
            Long projectId, Long reviewerId, ReviewDecision decision, Long analysisId) {

        ProjectReviewEntity revision = registrar(projectId, reviewerId, decision);
        revision.analysisId = Objects.requireNonNull(analysisId, "analysisId");
        revision.automated = true;
        return revision;
    }

    public ProjectReviewEntity comoAutorrevision() {
        this.selfReviewed = true;
        return this;
    }

    /** Asocia la rúbrica docente de cuatro criterios (1 a 5) a la decisión. */
    public ProjectReviewEntity conRubrica(
            Short pertinence, Short methodology, Short evidence, Short documentation) {
        this.rubricPertinence = pertinence;
        this.rubricMethodology = methodology;
        this.rubricEvidence = evidence;
        this.rubricDocumentation = documentation;
        return this;
    }

    public Short getRubricPertinence() {
        return rubricPertinence;
    }

    public Short getRubricMethodology() {
        return rubricMethodology;
    }

    public Short getRubricEvidence() {
        return rubricEvidence;
    }

    public Short getRubricDocumentation() {
        return rubricDocumentation;
    }

    public boolean esAutorrevision() {
        return selfReviewed;
    }

    public boolean esAutomatica() {
        return automated;
    }

    public Long getAnalysisId() {
        return analysisId;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getReviewerId() {
        return reviewerId;
    }

    public ReviewDecision getDecision() {
        return decision;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    @Override
    public String toString() {
        return "ProjectReviewEntity{id=" + id + ", projectId=" + projectId + ", decision=" + decision + "}";
    }
}
