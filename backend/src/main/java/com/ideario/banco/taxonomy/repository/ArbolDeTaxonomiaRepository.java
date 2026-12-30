package com.ideario.banco.taxonomy.repository;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lectura del árbol completo para el explorador en cascada del frontend.
 *
 * <p>Una sola sentencia con {@code LEFT JOIN}: el árbol se consulta entero y
 * resolverlo nivel a nivel sería la definición del problema N+1. El armado de
 * la jerarquía se hace en memoria a partir de las filas planas.
 */
@Repository
public class ArbolDeTaxonomiaRepository {

    private final JdbcTemplate jdbcTemplate;

    public ArbolDeTaxonomiaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** @param soloActivos filtra cada nivel por su propio {@code active} */
    public List<FilaDelArbol> filas(boolean soloActivos) {
        return jdbcTemplate.query(
                """
                SELECT universidad.id AS universidad_id,
                       universidad.name AS universidad_nombre,
                       universidad.acronym AS universidad_sigla,
                       universidad.active AS universidad_activa,
                       facultad.id AS facultad_id,
                       facultad.name AS facultad_nombre,
                       facultad.code AS facultad_codigo,
                       facultad.active AS facultad_activa,
                       asignatura.id AS asignatura_id,
                       asignatura.name AS asignatura_nombre,
                       asignatura.code AS asignatura_codigo,
                       asignatura.active AS asignatura_activa,
                       grupo.id AS grupo_id,
                       grupo.name AS grupo_nombre,
                       grupo.code AS grupo_codigo,
                       grupo.term AS grupo_periodo,
                       grupo.active AS grupo_activo,
                       COALESCE(conteo.proyectos, 0) AS grupo_proyectos
                FROM universities universidad
                LEFT JOIN faculties facultad
                       ON facultad.university_id = universidad.id
                      AND (? = FALSE OR facultad.active)
                LEFT JOIN subjects asignatura
                       ON asignatura.faculty_id = facultad.id
                      AND (? = FALSE OR asignatura.active)
                LEFT JOIN academic_groups grupo
                       ON grupo.subject_id = asignatura.id
                      AND (? = FALSE OR grupo.active)
                LEFT JOIN (
                    SELECT group_id, COUNT(*) AS proyectos
                    FROM projects
                    WHERE group_id IS NOT NULL
                    GROUP BY group_id
                ) conteo ON conteo.group_id = grupo.id
                WHERE (? = FALSE OR universidad.active)
                ORDER BY universidad.name, universidad.id,
                         facultad.name, facultad.id,
                         asignatura.name, asignatura.id,
                         grupo.code, grupo.term, grupo.id
                """,
                (fila, numero) -> new FilaDelArbol(
                        fila.getLong("universidad_id"),
                        fila.getString("universidad_nombre"),
                        fila.getString("universidad_sigla"),
                        fila.getBoolean("universidad_activa"),
                        (Long) fila.getObject("facultad_id"),
                        fila.getString("facultad_nombre"),
                        fila.getString("facultad_codigo"),
                        (Boolean) fila.getObject("facultad_activa"),
                        (Long) fila.getObject("asignatura_id"),
                        fila.getString("asignatura_nombre"),
                        fila.getString("asignatura_codigo"),
                        (Boolean) fila.getObject("asignatura_activa"),
                        (Long) fila.getObject("grupo_id"),
                        fila.getString("grupo_nombre"),
                        fila.getString("grupo_codigo"),
                        fila.getString("grupo_periodo"),
                        (Boolean) fila.getObject("grupo_activo"),
                        fila.getInt("grupo_proyectos")),
                soloActivos, soloActivos, soloActivos, soloActivos);
    }

    /** Fila plana del árbol; los niveles ausentes llegan nulos por el LEFT JOIN. */
    public record FilaDelArbol(
            long universidadId,
            String universidadNombre,
            String universidadSigla,
            boolean universidadActiva,
            Long facultadId,
            String facultadNombre,
            String facultadCodigo,
            Boolean facultadActiva,
            Long asignaturaId,
            String asignaturaNombre,
            String asignaturaCodigo,
            Boolean asignaturaActiva,
            Long grupoId,
            String grupoNombre,
            String grupoCodigo,
            String grupoPeriodo,
            Boolean grupoActivo,
            int grupoProyectos) {
    }
}
