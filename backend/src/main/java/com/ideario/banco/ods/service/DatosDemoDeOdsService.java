package com.ideario.banco.ods.service;

import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Construye evidencia ODS exclusivamente para el perfil de demostración.
 * Recibe escalares para que {@code demo} no conozca las tablas de este módulo.
 */
@Service
@Profile("demo")
public class DatosDemoDeOdsService {

    private final JdbcTemplate jdbcTemplate;

    public DatosDemoDeOdsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public long asegurarDeclaracionHumana(
            long proyectoId, long autorId, String categoria,
            String titulo, Instant declaradaEl) {
        List<Long> vigente = jdbcTemplate.queryForList("""
                SELECT id FROM project_sdg_declarations
                WHERE project_id = ? AND superseded_at IS NULL
                """, Long.class, proyectoId);
        if (!vigente.isEmpty()) {
            return vigente.getFirst();
        }

        Long declaracionId = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_declarations (
                    project_id, version, declared_by, created_at)
                VALUES (?, 1, ?, ?) RETURNING id
                """, Long.class, proyectoId, autorId, Timestamp.from(declaradaEl));
        if (declaracionId == null) {
            throw new IllegalStateException(
                    "La declaración ODS de demostración no devolvió identificador");
        }

        short principal = odsPrincipal(titulo, categoria);
        short secundario = odsSecundario(categoria);
        if (secundario == principal) {
            secundario = 17;
        }
        insertarContribucion(declaracionId, principal, true, titulo, declaradaEl);
        insertarContribucion(declaracionId, secundario, false, titulo, declaradaEl);
        return declaracionId;
    }

    @Transactional
    public void asegurarValidacionHumanaEnRevision(
            long declaracionId, long revisionId, Instant validadaEl) {
        Integer existentes = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_sdg_validation_events
                WHERE project_review_id = ?
                """, Integer.class, revisionId);
        if (existentes != null && existentes > 0) {
            return;
        }

        Long eventoId = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_validation_events (
                    declaration_id, project_id, project_review_id, created_at)
                SELECT declaracion.id, declaracion.project_id, ?, ?
                FROM project_sdg_declarations declaracion
                WHERE declaracion.id = ?
                RETURNING id
                """, Long.class, revisionId, Timestamp.from(validadaEl), declaracionId);
        if (eventoId == null) {
            throw new IllegalStateException(
                    "La validación ODS de demostración no devolvió identificador");
        }
        jdbcTemplate.update("""
                INSERT INTO project_sdg_validation_results (
                    validation_event_id, contribution_id, declaration_id,
                    result, observation, created_at)
                SELECT ?, contribucion.id, contribucion.declaration_id,
                       'validada', NULL, ?
                FROM project_sdg_contributions contribucion
                WHERE contribucion.declaration_id = ?
                """, eventoId, Timestamp.from(validadaEl), declaracionId);
    }

    private void insertarContribucion(
            long declaracionId, short numeroOds, boolean principal,
            String titulo, Instant declaradaEl) {
        jdbcTemplate.update("""
                INSERT INTO project_sdg_contributions (
                    declaration_id, sdg_number, contribution, primary_contribution,
                    automated, analysis_id, created_at)
                VALUES (?, ?, ?, ?, FALSE, NULL, ?)
                """, declaracionId, numeroOds, explicacion(numeroOds, titulo), principal,
                Timestamp.from(declaradaEl));
    }

    private static short odsPrincipal(String titulo, String categoria) {
        String tituloSeguro = titulo == null ? "" : titulo;
        String normalizado = Normalizer.normalize(tituloSeguro, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        if (contiene(normalizado, "agua", "desaliniz", "riego")) {
            return 6;
        }
        if (contiene(normalizado, "energia", "fotovolta")) {
            return 7;
        }
        if (contiene(normalizado, "escuela", "docente", "lectura", "educacion")) {
            return 4;
        }
        if (contiene(normalizado, "salud", "dengue", "prenatal")) {
            return 3;
        }
        if (contiene(normalizado, "genero")) {
            return 5;
        }
        if (contiene(normalizado, "pesca", "playa", "manglar", "microplastic")) {
            return 14;
        }
        if (contiene(normalizado, "bosque", "germoplasma", "ave", "frutal")) {
            return 15;
        }
        return switch (categoria == null ? "" : categoria) {
            case "agro" -> 2;
            case "ambiente" -> 13;
            case "edu" -> 4;
            case "ing" -> 9;
            case "salud" -> 3;
            case "sociales" -> 10;
            default -> 17;
        };
    }

    private static short odsSecundario(String categoria) {
        return switch (categoria == null ? "" : categoria) {
            case "agro" -> 12;
            case "ambiente" -> 15;
            case "edu", "salud" -> 10;
            case "ing" -> 11;
            case "sociales" -> 16;
            default -> 17;
        };
    }

    private static boolean contiene(String texto, String... fragmentos) {
        for (String fragmento : fragmentos) {
            if (texto.contains(fragmento)) {
                return true;
            }
        }
        return false;
    }

    private static String explicacion(short ods, String titulo) {
        String aporte = switch (ods) {
            case 2 -> "fortalece sistemas alimentarios y producción agropecuaria sostenible";
            case 3 -> "genera evidencia o soluciones para proteger la salud y el bienestar";
            case 4 -> "mejora oportunidades, prácticas o resultados educativos";
            case 5 -> "aborda brechas y violencias relacionadas con la igualdad de género";
            case 6 -> "mejora el acceso, la calidad o el uso sostenible del agua";
            case 7 -> "promueve acceso y uso de energía asequible y no contaminante";
            case 9 -> "desarrolla infraestructura, conocimiento o innovación aplicable";
            case 10 -> "reduce barreras que producen desigualdad o exclusión";
            case 11 -> "aporta a comunidades y asentamientos más sostenibles";
            case 12 -> "mejora el uso responsable de materiales y recursos";
            case 13 -> "produce respuestas de mitigación o adaptación al cambio climático";
            case 14 -> "protege ecosistemas y recursos marinos y costeros";
            case 15 -> "protege biodiversidad y ecosistemas terrestres";
            case 16 -> "fortalece gobernanza, acceso e instituciones inclusivas";
            case 17 -> "articula capacidades y alianzas para ejecutar la iniciativa";
            default -> "documenta una contribución verificable a la Agenda 2030";
        };
        String tituloVisible = (titulo == null || titulo.isBlank()) ? "Proyecto en borrador" : titulo;
        return "Declaración humana de demostración: «" + tituloVisible + "» " + aporte + ".";
    }
}
