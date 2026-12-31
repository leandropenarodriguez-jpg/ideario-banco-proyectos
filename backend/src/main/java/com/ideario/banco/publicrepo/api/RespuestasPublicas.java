package com.ideario.banco.publicrepo.api;

import com.ideario.banco.publicrepo.repository.ProyeccionPublica;
import java.time.Instant;
import java.util.List;

/**
 * Contrato del repositorio público.
 *
 * <p>Ni un solo campo llega aquí por herencia o por copia de otro DTO: cada uno
 * se escribe a mano porque cada uno es una decisión de privacidad (RN-010).
 */
public final class RespuestasPublicas {

    private RespuestasPublicas() {
    }

    public record Fila(
            String codigo,
            String titulo,
            String resumen,
            String categoria,
            String tipo,
            String departamento,
            String municipio,
            String autor,
            String tipoDeAutor,
            Short ano,
            Instant publicadoEl,
            Adjunto documentoPrincipal,
            /** Contribución ODS validada. Nunca la declarada sin revisar. */
            java.util.List<Ods> ods,
            String comunidad,
            Integer beneficiarios,
            String periodoAcademico) {

        public static Fila de(ProyeccionPublica.Fila fila) {
            return new Fila(
                    fila.codigo(), fila.titulo(), fila.resumen(), fila.categoria(), fila.tipo(),
                    fila.departamento(), fila.municipio(), fila.autor(), fila.tipoDeAutor(),
                    fila.ano(), fila.publicadoEl(), Adjunto.de(fila.documentoPrincipal()),
                    fila.ods().stream().map(Ods::de).toList(),
                    fila.comunidad(), fila.beneficiarios(), fila.periodoAcademico());
        }
    }

    public record Ods(int numero, String nombre, String color) {

        static Ods de(ProyeccionPublica.Ods ods) {
            return new Ods(ods.numero(), ods.nombre(), ods.color());
        }
    }

    public record Adjunto(String id, String nombre, long tamano) {

        public static Adjunto de(ProyeccionPublica.Adjunto adjunto) {
            if (adjunto == null) {
                return null;
            }
            return new Adjunto(adjunto.id(), adjunto.nombre(), adjunto.tamano());
        }
    }

    /** Opción de un desplegable de filtro. */
    public record Opcion(String id, String nombre) {

        public static Opcion de(ProyeccionPublica.Opcion opcion) {
            return new Opcion(opcion.id(), opcion.nombre());
        }
    }

    public record Ficha(
            String codigo,
            String titulo,
            String resumen,
            String planteamientoProblema,
            String justificacion,
            String objetivoGeneral,
            List<String> objetivosEspecificos,
            String metodologia,
            String impacto,
            List<String> palabrasClave,
            String categoria,
            String tipo,
            String departamento,
            String municipio,
            String universidad,
            String facultad,
            String autor,
            String tipoDeAutor,
            Short ano,
            Instant publicadoEl,
            List<Adjunto> adjuntos,
            List<Ods> ods,
            String comunidad,
            String aliadoComunitario,
            Integer beneficiarios,
            String periodoAcademico,
            String coautores,
            String tutorNombre) {

        public static Ficha de(ProyeccionPublica.Ficha ficha) {
            return new Ficha(
                    ficha.codigo(), ficha.titulo(), ficha.resumen(), ficha.planteamientoProblema(),
                    ficha.justificacion(), ficha.objetivoGeneral(), ficha.objetivosEspecificos(),
                    ficha.metodologia(), ficha.impacto(), ficha.palabrasClave(), ficha.categoria(),
                    ficha.tipo(), ficha.departamento(), ficha.municipio(), ficha.universidad(),
                    ficha.facultad(), ficha.autor(), ficha.tipoDeAutor(), ficha.ano(),
                    ficha.publicadoEl(),
                    ficha.adjuntos().stream().map(Adjunto::de).toList(),
                    ficha.ods().stream().map(Ods::de).toList(),
                    ficha.comunidad(), ficha.aliadoComunitario(), ficha.beneficiarios(),
                    ficha.periodoAcademico(), ficha.coautores(), ficha.tutorNombre());
        }
    }
}
