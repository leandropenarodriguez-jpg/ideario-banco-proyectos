package com.ideario.banco.demo;

import java.util.List;
import java.util.Map;

/**
 * Taxonomía académica de demostración de la Universidad del Magdalena.
 *
 * <p>El ecosistema institucional pertenece exclusivamente a la Universidad del
 * Magdalena (sede Santa Marta), cuyos grupos académicos formulan proyectos de
 * intervención en comunidades de todo el territorio Caribe.
 *
 * <p>{@code facultadPorCategoria} dirige la asignación de grupo de cada proyecto
 * según su categoría ({@code categories.slug}); lo que no aparece en el mapa cae
 * en la primera facultad.
 */
final class DatosDeTaxonomiaDemo {

    static final String SIGLA_UNIMAGDALENA = "UNIMAGDALENA";
    static final String NOMBRE_UNIMAGDALENA = "Universidad del Magdalena";

    private DatosDeTaxonomiaDemo() {
    }

    record Grupo(String nombre, String codigo, String periodo) {
    }

    record Asignatura(String nombre, String codigo, List<Grupo> grupos) {
    }

    record Facultad(String nombre, String codigo, List<Asignatura> asignaturas) {
    }

    record Universidad(
            String nombre,
            String sigla,
            String municipio,
            List<Facultad> facultades,
            Map<String, String> facultadPorCategoria) {
    }

    private static Grupo grupo(String codigo, String periodo) {
        return new Grupo("Grupo " + codigo.substring(1), codigo, periodo);
    }

    private static Asignatura asignatura(String nombre, String codigo, Grupo... grupos) {
        return new Asignatura(nombre, codigo, List.of(grupos));
    }

    private static Facultad facultad(String nombre, String codigo, Asignatura... asignaturas) {
        return new Facultad(nombre, codigo, List.of(asignaturas));
    }

    static final Universidad UNIMAGDALENA = new Universidad(
            NOMBRE_UNIMAGDALENA, SIGLA_UNIMAGDALENA, DatosDemo.SANTA_MARTA,
            List.of(
                    facultad("Facultad de Ingeniería", "ING",
                            asignatura("Proyecto de Grado I", "ING-401",
                                    grupo("G1", "2026-1"), grupo("G2", "2026-1")),
                            asignatura("Seminario de Investigación", "ING-302",
                                    grupo("G1", "2026-1"))),
                    facultad("Facultad de Ciencias de la Salud", "SAL",
                            asignatura("Proyecto de Grado I", "SAL-401",
                                    grupo("G1", "2026-1"), grupo("G2", "2026-1"))),
                    facultad("Facultad de Humanidades", "HUM",
                            asignatura("Trabajo de Grado", "HUM-401",
                                    grupo("G1", "2026-1"))),
                    facultad("Facultad de Ciencias Básicas", "CBA",
                            asignatura("Proyecto de Investigación", "CBA-401",
                                    grupo("G1", "2026-1"), grupo("G1", "2025-2"))),
                    facultad("Facultad de Ciencias de la Educación", "EDU",
                            asignatura("Proyecto Pedagógico Comunitario", "EDU-401",
                                    grupo("G1", "2026-1"))),
                    facultad("Facultad de Ciencias Empresariales y Económicas", "CEE",
                            asignatura("Taller de Emprendimiento y Territorio", "CEE-401",
                                    grupo("G1", "2026-1")))),
            Map.of(
                    "ing", "ING",
                    "salud", "SAL",
                    "sociales", "HUM",
                    "edu", "EDU",
                    "ambiente", "CBA",
                    "agro", "CBA"));

    static final List<Universidad> UNIVERSIDADES = List.of(UNIMAGDALENA);
}
