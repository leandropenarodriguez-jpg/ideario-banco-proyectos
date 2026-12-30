package com.ideario.banco.project.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "project_locations")
public class ProjectLocationEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private ProjectEntity project;

    @Column(name = "municipality_id", nullable = false)
    private Long municipalityId;

    @Column(name = "populated_center", length = 150)
    private String populatedCenter;

    @Column(length = 150)
    private String reservation;

    @Column(name = "is_affected_population", nullable = false)
    private boolean isAffectedPopulation;

    @Column(name = "is_target_population", nullable = false)
    private boolean isTargetPopulation;

    /**
     * El punto exacto, cuando alguien lo declara. Sin él, la lectura territorial
     * usa el centroide del municipio: <strong>no se inventa una coordenada</strong>
     * para una ubicación que nadie situó.
     */
    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    protected ProjectLocationEntity() {
    }

    public ProjectLocationEntity(ProjectEntity project, Long municipalityId) {
        this.project = Objects.requireNonNull(project, "project");
        this.municipalityId = Objects.requireNonNull(municipalityId, "municipalityId");
        this.isAffectedPopulation = false;
        this.isTargetPopulation = false;
    }

    public Long getId() {
        return id;
    }

    public Long getMunicipalityId() {
        return municipalityId;
    }

    public String getPopulatedCenter() {
        return populatedCenter;
    }

    public void setPopulatedCenter(String populatedCenter) {
        this.populatedCenter = populatedCenter;
    }

    public String getReservation() {
        return reservation;
    }

    public void setReservation(String reservation) {
        this.reservation = reservation;
    }

    public boolean isAffectedPopulation() {
        return isAffectedPopulation;
    }

    public void setAffectedPopulation(boolean affectedPopulation) {
        this.isAffectedPopulation = affectedPopulation;
    }

    public boolean isTargetPopulation() {
        return isTargetPopulation;
    }

    public void setTargetPopulation(boolean targetPopulation) {
        this.isTargetPopulation = targetPopulation;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    /**
     * Sitúa la ubicación en un punto, o la deja sin situar pasando los dos en
     * nulo.
     *
     * <p>Se fijan juntos y no con dos setters porque <strong>media coordenada no
     * sitúa nada</strong>: con dos accesos independientes, cualquier código que
     * olvidara el segundo dejaría la fila en un estado que la base rechaza, y el
     * fallo aparecería al guardar y no al asignar. La misma regla está en el
     * CHECK de la V27; aquí se impone antes de llegar a la base para que el
     * error diga qué pasó.
     */
    public void situarEn(BigDecimal latitude, BigDecimal longitude) {
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException(
                    "Una ubicación se sitúa con latitud y longitud, o con ninguna de las dos");
        }
        exigirRango(latitude, 90, "latitud");
        exigirRango(longitude, 180, "longitud");
        this.latitude = latitude;
        this.longitude = longitude;
    }

    private static void exigirRango(BigDecimal valor, int limite, String nombre) {
        if (valor != null && valor.abs().compareTo(BigDecimal.valueOf(limite)) > 0) {
            throw new IllegalArgumentException(
                    "La " + nombre + " está fuera del rango permitido: " + valor);
        }
    }
}
