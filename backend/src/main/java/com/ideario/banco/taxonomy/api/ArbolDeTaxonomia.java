package com.ideario.banco.taxonomy.api;

import java.util.List;

/** Jerarquía completa para el explorador en cascada del frontend. */
public record ArbolDeTaxonomia(List<UniversidadDelArbol> universidades) {

    public record UniversidadDelArbol(
            Long id,
            String nombre,
            String sigla,
            boolean activa,
            List<FacultadDelArbol> facultades) {
    }

    public record FacultadDelArbol(
            Long id,
            String nombre,
            String codigo,
            boolean activa,
            List<AsignaturaDelArbol> asignaturas) {
    }

    public record AsignaturaDelArbol(
            Long id,
            String nombre,
            String codigo,
            boolean activa,
            List<GrupoDelArbol> grupos) {
    }

    /**
     * El conteo de proyectos solo viaja en el grupo: los niveles superiores lo
     * agregan sumando sus descendientes, así que repetirlo sería redundante y
     * abriría la puerta a que ambos valores se contradigan.
     */
    public record GrupoDelArbol(
            Long id,
            String nombre,
            String codigo,
            String periodo,
            boolean activa,
            int proyectos) {
    }
}
