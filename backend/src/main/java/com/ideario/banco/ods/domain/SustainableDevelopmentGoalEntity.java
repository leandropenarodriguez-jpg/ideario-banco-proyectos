package com.ideario.banco.ods.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Objetivo oficial y cerrado de la Agenda 2030. Solo se lee; Flyway lo siembra. */
@Entity
@Table(name = "sustainable_development_goals")
public class SustainableDevelopmentGoalEntity {

    @Id
    private Short number;

    @Column(name = "name_es", nullable = false, unique = true, length = 160)
    private String nameEs;

    @Column(name = "color_hex", nullable = false, length = 7)
    private String colorHex;

    protected SustainableDevelopmentGoalEntity() {
    }

    public short getNumber() {
        return number;
    }

    public String getNameEs() {
        return nameEs;
    }

    public String getColorHex() {
        return colorHex;
    }
}
