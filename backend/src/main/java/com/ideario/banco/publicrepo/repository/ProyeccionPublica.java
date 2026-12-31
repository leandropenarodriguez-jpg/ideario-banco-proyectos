package com.ideario.banco.publicrepo.repository;

import java.time.Instant;
import java.util.List;

/**
 * Lo único que el sistema muestra a un visitante anónimo.
 *
 * <p>Son tipos propios y no el DTO del administrador con campos quitados: el día
 * que alguien añada un campo al DTO compartido lo publicaría sin enterarse. Que
 * el tipo sea distinto obliga a decidir, campo a campo, que algo es publicable.
 *
 * <p>Del autor viajan <strong>nombre y tipo</strong> (RN-010). Nunca el correo,
 * ni el identificador interno, ni el estado de la cuenta.
 */
public final class ProyeccionPublica {

    private ProyeccionPublica() {
    }

    /** Fila del listado público. */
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
            /**
             * Contribución ODS ya validada. Se rellena en un segundo paso, no en
             * la consulta del listado: unirla allí multiplicaría cada proyecto
             * por sus objetivos y habría que volver a plegarlo.
             */
            java.util.List<Ods> ods,
            String comunidad,
            Integer beneficiarios,
            String periodoAcademico) {

        public Fila conOds(java.util.List<Ods> objetivos) {
            return new Fila(codigo, titulo, resumen, categoria, tipo, departamento, municipio,
                    autor, tipoDeAutor, ano, publicadoEl, documentoPrincipal, objetivos,
                    comunidad, beneficiarios, periodoAcademico);
        }
    }

    /**
     * Un objetivo al que el proyecto contribuye, **ya validado**. Lo declarado y
     * sin revisar no sale a la cara pública: publicar como cierto algo que la
     * revisión no confirmó es exactamente lo que la validación existe para
     * evitar.
     */
    public record Ods(int numero, String nombre, String color) {
    }

    /** Ficha completa de un proyecto publicado. */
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
            /** Contribución ODS validada; se rellena aparte, igual que en el listado. */
            List<Ods> ods,
            String comunidad,
            String aliadoComunitario,
            Integer beneficiarios,
            String periodoAcademico,
            String coautores,
            String tutorNombre) {

        public Ficha conOds(List<Ods> objetivos) {
            return new Ficha(codigo, titulo, resumen, planteamientoProblema, justificacion,
                    objetivoGeneral, objetivosEspecificos, metodologia, impacto, palabrasClave,
                    categoria, tipo, departamento, municipio, universidad, facultad, autor,
                    tipoDeAutor, ano, publicadoEl, adjuntos, objetivos,
                    comunidad, aliadoComunitario, beneficiarios, periodoAcademico, coautores,
                    tutorNombre);
        }
    }

    /** Adjunto que el autor marcó como público y sigue vivo. */
    public record Adjunto(String id, String nombre, long tamano) {
    }

    /** Opción de un desplegable de filtro: identificador y nombre, nada más. */
    public record Opcion(String id, String nombre) {
    }

    /** Proyecto que puede compararse sin sacar ningún dato de la cara privada. */
    public record Candidato(String codigo, String titulo, int porcentajeParecido) {
    }
}
