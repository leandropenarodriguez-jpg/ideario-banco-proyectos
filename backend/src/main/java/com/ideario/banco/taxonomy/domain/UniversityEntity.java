package com.ideario.banco.taxonomy.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Universidad, raíz de la jerarquía académica. Su identidad estable es la
 * sigla: renombrarla la actualiza, no crea otra. Se desactiva, nunca se borra
 * (RN-007): los niveles inferiores y los proyectos siguen referenciándola.
 */
@Entity
@Table(name = "universities")
public class UniversityEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "municipality_id", nullable = false)
    private Long municipalityId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, unique = true, length = 32)
    private String acronym;

    @Column(nullable = false)
    private boolean active = true;

    protected UniversityEntity() {
    }

    private UniversityEntity(String name, String acronym, Long municipalityId) {
        this.name = name;
        this.acronym = acronym;
        this.municipalityId = municipalityId;
    }

    public static UniversityEntity crear(String nombre, String sigla, Long municipioId) {
        return new UniversityEntity(
                textoObligatorio(nombre, "La universidad exige un nombre"),
                textoObligatorio(sigla, "La universidad exige una sigla"),
                Objects.requireNonNull(municipioId, "municipioId"));
    }

    public void renombrar(String nuevoNombre) {
        this.name = textoObligatorio(nuevoNombre, "La universidad exige un nombre");
    }

    public void reubicar(Long nuevoMunicipioId) {
        this.municipalityId = Objects.requireNonNull(nuevoMunicipioId, "nuevoMunicipioId");
    }

    public void desactivar() {
        this.active = false;
    }

    public void activar() {
        this.active = true;
    }

    /** Solo una universidad activa admite proyectos nuevos en su jerarquía. */
    public boolean admiteProyectosNuevos() {
        return active;
    }

    private static String textoObligatorio(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor.strip();
    }

    public Long getId() {
        return id;
    }

    public Long getMunicipalityId() {
        return municipalityId;
    }

    public String getName() {
        return name;
    }

    public String getAcronym() {
        return acronym;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return "UniversityEntity{id=" + id + ", acronym=" + acronym + ", active=" + active + "}";
    }
}
