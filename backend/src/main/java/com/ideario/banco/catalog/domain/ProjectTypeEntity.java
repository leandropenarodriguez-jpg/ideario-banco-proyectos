package com.ideario.banco.catalog.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de tipos de proyecto (RF-012). Se desactiva, nunca se borra
 * (RN-007): los proyectos existentes siguen referenciándolo.
 */
@Entity
@Table(name = "project_types")
public class ProjectTypeEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false)
    private boolean active = true;

    protected ProjectTypeEntity() {
    }

    private ProjectTypeEntity(String name) {
        this.name = name;
    }

    public static ProjectTypeEntity crear(String name) {
        return new ProjectTypeEntity(nombreValido(name));
    }

    public void renombrar(String nuevoNombre) {
        this.name = nombreValido(nuevoNombre);
    }

    public void desactivar() {
        this.active = false;
    }

    public void activar() {
        this.active = true;
    }

    /** Solo un tipo activo admite proyectos nuevos. */
    public boolean admiteProyectosNuevos() {
        return active;
    }

    private static String nombreValido(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El tipo de proyecto exige un nombre");
        }
        return name.strip();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return "ProjectTypeEntity{id=" + id + ", name=" + name + ", active=" + active + "}";
    }
}
