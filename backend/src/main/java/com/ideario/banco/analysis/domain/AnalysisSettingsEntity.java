package com.ideario.banco.analysis.domain;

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
 * Modo de análisis vigente. Una fila global —con {@code facultyId} nulo— y como
 * mucho una por facultad, que la anula.
 */
@Entity
@Table(name = "analysis_settings")
public class AnalysisSettingsEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "faculty_id")
    private Long facultyId;

    @Convert(converter = ModoDeAnalisisConverter.class)
    @Column(nullable = false, length = 20)
    private ModoDeAnalisis mode;

    @Column(name = "updated_by")
    private Long updatedBy;

    protected AnalysisSettingsEntity() {
    }

    private AnalysisSettingsEntity(Long facultyId, ModoDeAnalisis mode, Long updatedBy) {
        this.facultyId = facultyId;
        this.mode = mode;
        this.updatedBy = updatedBy;
    }

    public static AnalysisSettingsEntity global(ModoDeAnalisis modo, Long actorId) {
        return new AnalysisSettingsEntity(null, Objects.requireNonNull(modo, "modo"), actorId);
    }

    public static AnalysisSettingsEntity paraFacultad(
            Long facultadId, ModoDeAnalisis modo, Long actorId) {
        return new AnalysisSettingsEntity(
                Objects.requireNonNull(facultadId, "facultadId"),
                Objects.requireNonNull(modo, "modo"), actorId);
    }

    /** Cambiar el modo deja constancia de quién lo cambió. */
    public void cambiarA(ModoDeAnalisis modo, Long actorId) {
        this.mode = Objects.requireNonNull(modo, "modo");
        this.updatedBy = actorId;
    }

    public Long getId() {
        return id;
    }

    public Long getFacultyId() {
        return facultyId;
    }

    public ModoDeAnalisis getMode() {
        return mode;
    }

    public Long getUpdatedBy() {
        return updatedBy;
    }

    @Override
    public String toString() {
        return "AnalysisSettingsEntity{facultyId=" + facultyId + ", mode=" + mode + "}";
    }
}
