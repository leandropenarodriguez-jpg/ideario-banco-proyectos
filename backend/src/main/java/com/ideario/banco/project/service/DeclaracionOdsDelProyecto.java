package com.ideario.banco.project.service;

/** Puerto escalar: el módulo de proyectos no conoce entidades ni repositorios ODS. */
public interface DeclaracionOdsDelProyecto {

    boolean existeDeclaracionVigente(Long proyectoId);
}
