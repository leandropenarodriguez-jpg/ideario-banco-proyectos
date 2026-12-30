package com.ideario.banco.ods;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class EsquemaOdsTest extends IntegracionApiTest {

    private long autorId;
    private long adminId;
    private long proyectoA;
    private long proyectoB;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                "autor@ideario.co", "Autor", "Clave.Segura1",
                RoleName.ESTUDIANTE, true, "aprobada");
        adminId = datos.crearUsuario(
                "admin@ideario.co", "Admin", "Clave.Segura1",
                RoleName.ADMINISTRADOR, true, "aprobada");
        proyectoA = datos.crearProyecto("PRY-2026-ODS-A", "A", autorId, "en_revision");
        proyectoB = datos.crearProyecto("PRY-2026-ODS-B", "B", autorId, "en_revision");
    }

    @Test
    void unResultadoNoPuedeCruzarDeclaraciones() {
        long declaracionA = declaracion(proyectoA);
        long declaracionB = declaracion(proyectoB);
        long contribucionA = contribucion(declaracionA, 1);
        long contribucionB = contribucion(declaracionB, 2);
        long revisionA = revision(proyectoA);
        long eventoA = evento(declaracionA, proyectoA, revisionA);

        assertThatThrownBy(() -> resultado(eventoA, contribucionB, declaracionA))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> resultado(eventoA, contribucionA, declaracionB))
                .isInstanceOf(DataIntegrityViolationException.class);

        resultado(eventoA, contribucionA, declaracionA);
    }

    @Test
    void unEventoNoPuedeUsarRevisionNiHistorialDeOtroProyecto() {
        long declaracionA = declaracion(proyectoA);
        long revisionB = revision(proyectoB);
        long historialB = jdbcTemplate.queryForObject("""
                SELECT id FROM project_status_history
                WHERE project_id = ? ORDER BY id DESC LIMIT 1
                """, Long.class, proyectoB);

        assertThatThrownBy(() -> evento(declaracionA, proyectoA, revisionB))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO project_sdg_validation_events (
                    declaration_id, project_id, publication_history_id)
                VALUES (?, ?, ?)
                """, declaracionA, proyectoA, historialB))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void automatizacionYOrigenDelEventoSonEstructurales() {
        long declaracion = declaracion(proyectoA);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO project_sdg_contributions (
                    declaration_id, sdg_number, contribution, primary_contribution,
                    automated, analysis_id)
                VALUES (?, 1, 'Aporte automático sin análisis', TRUE, TRUE, NULL)
                """, declaracion)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO project_sdg_validation_events (
                    declaration_id, project_id, project_review_id, publication_history_id)
                VALUES (?, ?, NULL, NULL)
                """, declaracion, proyectoA)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void soloPuedeExistirUnaVersionVigentePorProyecto() {
        declaracion(proyectoA);

        assertThatThrownBy(() -> declaracion(proyectoA))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private long declaracion(long proyectoId) {
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_declarations (
                    project_id, version, declared_by)
                VALUES (?, 1, ?) RETURNING id
                """, Long.class, proyectoId, autorId);
        return java.util.Objects.requireNonNull(id);
    }

    private long contribucion(long declaracionId, int ods) {
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_contributions (
                    declaration_id, sdg_number, contribution, primary_contribution,
                    automated, analysis_id)
                VALUES (?, ?, 'Contribución verificable', TRUE, FALSE, NULL)
                RETURNING id
                """, Long.class, declaracionId, ods);
        return java.util.Objects.requireNonNull(id);
    }

    private long revision(long proyectoId) {
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO project_reviews (
                    project_id, reviewer_id, decision, reviewed_at,
                    created_at, updated_at)
                VALUES (?, ?, 'aprobado', CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, proyectoId, adminId);
        return java.util.Objects.requireNonNull(id);
    }

    private long evento(long declaracionId, long proyectoId, long revisionId) {
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_validation_events (
                    declaration_id, project_id, project_review_id)
                VALUES (?, ?, ?) RETURNING id
                """, Long.class, declaracionId, proyectoId, revisionId);
        return java.util.Objects.requireNonNull(id);
    }

    private void resultado(long eventoId, long contribucionId, long declaracionId) {
        jdbcTemplate.update("""
                INSERT INTO project_sdg_validation_results (
                    validation_event_id, contribution_id, declaration_id, result)
                VALUES (?, ?, ?, 'validada')
                """, eventoId, contribucionId, declaracionId);
    }
}
