package com.ideario.banco.taxonomy.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Evidencia de una carga masiva aplicada: quién la aplicó, cuándo y con qué
 * resultado. No tiene camino de borrado ni de edición: es un registro de
 * auditoría (Planeación §19.3), no un dato administrable.
 */
@Entity
@Table(name = "taxonomy_imports")
public class TaxonomyImportEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "applied_by", nullable = false)
    private Long appliedBy;

    @Column(nullable = false, length = 64)
    private String version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private String summary;

    protected TaxonomyImportEntity() {
    }

    private TaxonomyImportEntity(Long appliedBy, String version, String summary) {
        this.appliedBy = appliedBy;
        this.version = version;
        this.summary = summary;
    }

    public static TaxonomyImportEntity registrar(Long administradorId, String version, String resumenJson) {
        Objects.requireNonNull(administradorId, "administradorId");
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("La carga exige una versión");
        }
        if (resumenJson == null || resumenJson.isBlank()) {
            throw new IllegalArgumentException("La carga exige un resumen");
        }
        return new TaxonomyImportEntity(administradorId, version.strip(), resumenJson);
    }

    public Long getId() {
        return id;
    }

    public Long getAppliedBy() {
        return appliedBy;
    }

    public String getVersion() {
        return version;
    }

    public String getSummary() {
        return summary;
    }

    @Override
    public String toString() {
        return "TaxonomyImportEntity{id=" + id + ", appliedBy=" + appliedBy
                + ", version=" + version + "}";
    }
}
