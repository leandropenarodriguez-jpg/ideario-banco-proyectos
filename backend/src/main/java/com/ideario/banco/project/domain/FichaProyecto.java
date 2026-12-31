package com.ideario.banco.project.domain;

import java.util.List;

/**
 * Contenido editable de la ficha estructurada (Planeación §7, secciones A–D).
 * Agrupa lo que el autor puede modificar; lo que no está aquí (código, dueño,
 * estado) no es editable por definición y ningún camino de datos del cliente
 * puede alcanzarlo.
 */
public record FichaProyecto(
        String title,
        Long categoryId,
        Long projectTypeId,
        Long municipalityId,
        String summary,
        String problemStatement,
        String justification,
        String generalObjective,
        List<String> specificObjectives,
        String methodology,
        String impact,
        List<String> keywords,
        Short year,
        String communityName,
        String communityAlly,
        Integer beneficiariesCount,
        String academicPeriod,
        String coauthors) {

    public FichaProyecto {
        specificObjectives = specificObjectives == null ? List.of() : List.copyOf(specificObjectives);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }

    public FichaProyecto(
            String title,
            Long categoryId,
            Long projectTypeId,
            Long municipalityId,
            String summary,
            String problemStatement,
            String justification,
            String generalObjective,
            List<String> specificObjectives,
            String methodology,
            String impact,
            List<String> keywords,
            Short year) {
        this(title, categoryId, projectTypeId, municipalityId, summary, problemStatement,
                justification, generalObjective, specificObjectives, methodology, impact,
                keywords, year, null, null, null, null, null);
    }
}
