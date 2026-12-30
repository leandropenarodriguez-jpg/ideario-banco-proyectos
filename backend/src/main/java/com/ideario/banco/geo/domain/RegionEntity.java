package com.ideario.banco.geo.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Región natural del país. Están sembradas las seis; `enabled` dice cuál opera
 * y solo gobierna lo que se ofrece en pantalla, nunca lo que se permite hacer.
 */
@Entity
@Table(name = "regions")
public class RegionEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, unique = true, length = 40)
    private String slug;

    @Column(nullable = false)
    private boolean enabled;

    /** Orden de norte a sur, el que se enseña; el alfabético no dice nada. */
    @Column(name = "display_order", nullable = false)
    private Short displayOrder;

    protected RegionEntity() {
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

    public boolean isEnabled() {
        return enabled;
    }

    public Short getDisplayOrder() {
        return displayOrder;
    }

    @Override
    public String toString() {
        return "RegionEntity{id=" + id + ", slug=" + slug + "}";
    }
}
