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
 * Grupo de una asignatura en un periodo académico. El mismo grupo se repite
 * cada semestre, por eso su identidad es código + periodo dentro de la
 * asignatura. Es el nivel al que se ancla un proyecto (`projects.group_id`).
 */
@Entity
@Table(name = "academic_groups")
public class AcademicGroupEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 32)
    private String code;

    @Column(nullable = false, length = 16)
    private String term;

    @Column(nullable = false)
    private boolean active = true;

    protected AcademicGroupEntity() {
    }

    private AcademicGroupEntity(Long subjectId, String name, String code, String term) {
        this.subjectId = subjectId;
        this.name = name;
        this.code = code;
        this.term = term;
    }

    public static AcademicGroupEntity crear(
            Long asignaturaId, String nombre, String codigo, String periodo) {
        return new AcademicGroupEntity(
                Objects.requireNonNull(asignaturaId, "asignaturaId"),
                textoObligatorio(nombre, "El grupo exige un nombre"),
                textoObligatorio(codigo, "El grupo exige un código"),
                textoObligatorio(periodo, "El grupo exige un periodo"));
    }

    public void renombrar(String nuevoNombre) {
        this.name = textoObligatorio(nuevoNombre, "El grupo exige un nombre");
    }

    public void desactivar() {
        this.active = false;
    }

    public void activar() {
        this.active = true;
    }

    /** Solo un grupo activo admite proyectos nuevos. */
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

    public Long getSubjectId() {
        return subjectId;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public String getTerm() {
        return term;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return "AcademicGroupEntity{id=" + id + ", code=" + code + ", term=" + term
                + ", active=" + active + "}";
    }
}
