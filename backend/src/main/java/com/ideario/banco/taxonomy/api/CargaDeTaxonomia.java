package com.ideario.banco.taxonomy.api;

import java.util.List;

/**
 * JSON oficial de la taxonomía completa. La identidad de cada nodo es su clave
 * natural (sigla, código, código+periodo), nunca el nombre: renombrar
 * actualiza, no crea. Lo que está en la base y no aparece aquí se desactiva.
 */
public record CargaDeTaxonomia(String version, List<UniversidadCarga> universidades) {

    public record UniversidadCarga(
            String nombre,
            String sigla,
            String codigoMunicipioDane,
            List<FacultadCarga> facultades) {

        public List<FacultadCarga> facultadesODefecto() {
            return facultades == null ? List.of() : facultades;
        }
    }

    public record FacultadCarga(String nombre, String codigo, List<AsignaturaCarga> asignaturas) {

        public List<AsignaturaCarga> asignaturasODefecto() {
            return asignaturas == null ? List.of() : asignaturas;
        }
    }

    public record AsignaturaCarga(String nombre, String codigo, List<GrupoCarga> grupos) {

        public List<GrupoCarga> gruposODefecto() {
            return grupos == null ? List.of() : grupos;
        }
    }

    public record GrupoCarga(String nombre, String codigo, String periodo) {
    }
}
