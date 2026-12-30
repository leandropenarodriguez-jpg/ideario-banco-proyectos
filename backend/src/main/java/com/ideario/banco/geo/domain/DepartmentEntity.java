package com.ideario.banco.geo.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** División político-administrativa DANE. Solo lectura: se puebla por semilla. */
@Entity
@Table(name = "departments")
public class DepartmentEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "dane_code", nullable = false, unique = true, length = 2)
    private String daneCode;

    @Column(name = "region_id", nullable = false)
    private Long regionId;

    protected DepartmentEntity() {
    }

    public Long getId() {
        return id;
    }

    public Long getRegionId() {
        return regionId;
    }

    public String getName() {
        return name;
    }

    public String getDaneCode() {
        return daneCode;
    }

    @Override
    public String toString() {
        return "DepartmentEntity{id=" + id + ", daneCode=" + daneCode + "}";
    }
}
