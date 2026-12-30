package com.ideario.banco.catalog.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de categorías (RF-012). Se desactiva, nunca se borra (RN-007):
 * los proyectos existentes siguen referenciándola.
 */
@Entity
@Table(name = "categories")
public class CategoryEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    /**
     * Identidad estable con la que el frontend colorea la categoría. No se
     * deriva del nombre ni cambia al renombrar: si lo hiciera, un cambio de
     * redacción movería el color de todas las barras del panel.
     */
    @Column(nullable = false, unique = true, length = 32)
    private String slug;

    @Column(nullable = false)
    private boolean active = true;

    protected CategoryEntity() {
    }

    private CategoryEntity(String name, String slug) {
        this.name = name;
        this.slug = slug;
    }

    public static CategoryEntity crear(String name, String slug) {
        return new CategoryEntity(nombreValido(name), slugValido(slug));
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

    /** Solo una categoría activa admite proyectos nuevos. */
    public boolean admiteProyectosNuevos() {
        return active;
    }

    private static String nombreValido(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("La categoría exige un nombre");
        }
        return name.strip();
    }

    /** Minúsculas, dígitos y guion: es una clave, no un texto para leer. */
    private static String slugValido(String slug) {
        if (slug == null || !slug.strip().matches("[a-z0-9][a-z0-9-]{0,31}")) {
            throw new IllegalArgumentException(
                    "La clave de la categoría admite minúsculas, dígitos y guiones (hasta 32)");
        }
        return slug.strip();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public String toString() {
        return "CategoryEntity{id=" + id + ", name=" + name + ", active=" + active + "}";
    }
}
