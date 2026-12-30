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
 * Facultad de una universidad. Su identidad estable es el código dentro de la
 * universidad. Se desactiva, nunca se borra (RN-007).
 */
@Entity
@Table(name = "faculties")
public class FacultyEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "university_id", nullable = false)
    private Long universityId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 32)
    private String code;

    @Column(nullable = false)
    private boolean active = true;

    protected FacultyEntity() {
    }

    private FacultyEntity(Long universityId, String name, String code) {
        this.universityId = universityId;
        this.name = name;
        this.code = code;
    }

    public static FacultyEntity crear(Long universidadId, String nombre, String codigo) {
        return new FacultyEntity(
                Objects.requireNonNull(universidadId, "universidadId"),
                textoObligatorio(nombre, "La facultad exige un nombre"),
                textoObligatorio(codigo, "La facultad exige un código"));
    }

    public void renombrar(String nuevoNombre) {
        this.name = textoObligatorio(nuevoNombre, "La facultad exige un nombre");
    }

    public void desactivar() {
        this.active = false;
    }

    public void activar() {
        this.active = true;
    }

    /** Solo una facultad activa admite proyectos nuevos en su jerarquía. */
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

    public Long getUniversityId() {
        return universityId;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return "FacultyEntity{id=" + id + ", code=" + code + ", active=" + active + "}";
    }
}
