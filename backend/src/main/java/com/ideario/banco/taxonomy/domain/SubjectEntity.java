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
 * Asignatura o curso de una facultad. Su identidad estable es el código dentro
 * de la facultad. Se desactiva, nunca se borra (RN-007).
 */
@Entity
@Table(name = "subjects")
public class SubjectEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "faculty_id", nullable = false)
    private Long facultyId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 32)
    private String code;

    @Column(nullable = false)
    private boolean active = true;

    protected SubjectEntity() {
    }

    private SubjectEntity(Long facultyId, String name, String code) {
        this.facultyId = facultyId;
        this.name = name;
        this.code = code;
    }

    public static SubjectEntity crear(Long facultadId, String nombre, String codigo) {
        return new SubjectEntity(
                Objects.requireNonNull(facultadId, "facultadId"),
                textoObligatorio(nombre, "La asignatura exige un nombre"),
                textoObligatorio(codigo, "La asignatura exige un código"));
    }

    public void renombrar(String nuevoNombre) {
        this.name = textoObligatorio(nuevoNombre, "La asignatura exige un nombre");
    }

    public void desactivar() {
        this.active = false;
    }

    public void activar() {
        this.active = true;
    }

    /** Solo una asignatura activa admite proyectos nuevos en su jerarquía. */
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

    public Long getFacultyId() {
        return facultyId;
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
        return "SubjectEntity{id=" + id + ", code=" + code + ", active=" + active + "}";
    }
}
