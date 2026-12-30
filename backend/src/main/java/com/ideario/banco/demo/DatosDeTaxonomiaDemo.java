package com.ideario.banco.demo;

import java.util.List;
import java.util.Map;

/**
 * Taxonomía académica de demostración: las cuatro universidades públicas de
 * los municipios sembrados en `V2`, con facultades y asignaturas de proyecto
 * de grado verosímiles.
 *
 * <p>`facultadPorCategoria` dirige la asignación de grupo de cada proyecto
 * según su categoría (`categories.slug`); lo que no aparece en el mapa cae en
 * la primera facultad de la universidad.
 */
final class DatosDeTaxonomiaDemo {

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

    static final List<Universidad> UNIVERSIDADES = List.of(
            new Universidad(
                    "Universidad del Magdalena", "UNIMAGDALENA", DatosDemo.SANTA_MARTA,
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
                                            grupo("G1", "2026-1"), grupo("G1", "2025-2")))),
                    Map.of("ing", "ING", "salud", "SAL", "sociales", "HUM",
                            "edu", "HUM", "ambiente", "CBA", "agro", "CBA")),
            new Universidad(
                    "Universidad del Atlántico", "UNIATLANTICO", DatosDemo.BARRANQUILLA,
                    List.of(
                            facultad("Facultad de Ingeniería", "ING",
                                    asignatura("Proyecto de Grado I", "ING-401",
                                            grupo("G1", "2026-1"), grupo("G2", "2026-1")),
                                    asignatura("Proyecto de Grado II", "ING-402",
                                            grupo("G1", "2026-1"))),
                            facultad("Facultad de Ciencias de la Educación", "EDU",
                                    asignatura("Trabajo de Grado", "EDU-401",
                                            grupo("G1", "2026-1"))),
                            facultad("Facultad de Química y Farmacia", "QF",
                                    asignatura("Proyecto de Investigación", "QF-401",
                                            grupo("G1", "2026-1")))),
                    Map.of("ing", "ING", "edu", "EDU", "sociales", "EDU",
                            "salud", "QF", "ambiente", "QF", "agro", "ING")),
            new Universidad(
                    "Universidad de La Guajira", "UNIGUAJIRA", DatosDemo.RIOHACHA,
                    List.of(
                            facultad("Facultad de Ingeniería", "ING",
                                    asignatura("Proyecto de Grado", "ING-401",
                                            grupo("G1", "2026-1"))),
                            facultad("Facultad de Ciencias Sociales y Humanas", "SOC",
                                    asignatura("Trabajo de Grado", "SOC-401",
                                            grupo("G1", "2026-1"), grupo("G2", "2026-1"))),
                            facultad("Facultad de Ciencias de la Educación", "EDU",
                                    asignatura("Proyecto Pedagógico", "EDU-401",
                                            grupo("G1", "2026-1")))),
                    Map.of("ing", "ING", "sociales", "SOC", "edu", "EDU",
                            "salud", "SOC", "ambiente", "ING", "agro", "ING")),
            new Universidad(
                    "Universidad Popular del Cesar", "UNICESAR", DatosDemo.VALLEDUPAR,
                    List.of(
                            facultad("Facultad de Ingenierías y Tecnológicas", "ING",
                                    asignatura("Proyecto de Grado I", "ING-401",
                                            grupo("G1", "2026-1"), grupo("G2", "2026-1"))),
                            facultad(
                                    "Facultad de Ciencias Administrativas, Contables y Económicas",
                                    "ACE",
                                    asignatura("Trabajo de Grado", "ACE-401",
                                            grupo("G1", "2026-1"))),
                            facultad("Facultad de Ciencias de la Salud", "SAL",
                                    asignatura("Proyecto de Investigación", "SAL-401",
                                            grupo("G1", "2026-1"))),
                            facultad("Facultad de Ciencias Básicas y de la Educación", "EDU",
                                    asignatura("Proyecto Pedagógico", "EDU-401",
                                            grupo("G1", "2026-1")))),
                    Map.of("ing", "ING", "agro", "ING", "salud", "SAL",
                            "edu", "EDU", "sociales", "ACE", "ambiente", "ING")));
}
