package com.ideario.banco.export.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lectura paginada para la exportación.
 *
 * <p>Se lee por páginas y se escribe cada una en la respuesta: construir el CSV
 * entero en memoria antes de enviarlo hace que la exportación crezca con el
 * tamaño de la base, y con diez mil proyectos tumba el proceso.
 */
@Repository
public class ExportacionRepository {

    private static final String ORIGEN = """
            FROM projects proyecto
            LEFT JOIN categories categoria ON categoria.id = proyecto.category_id
            LEFT JOIN project_types tipo ON tipo.id = proyecto.project_type_id
            LEFT JOIN municipalities municipio ON municipio.id = proyecto.municipality_id
            LEFT JOIN departments departamento ON departamento.id = municipio.department_id
            LEFT JOIN academic_groups grupo ON grupo.id = proyecto.group_id
            LEFT JOIN subjects asignatura ON asignatura.id = grupo.subject_id
            LEFT JOIN faculties facultad ON facultad.id = asignatura.faculty_id
            LEFT JOIN universities universidad ON universidad.id = facultad.university_id
            LEFT JOIN project_authors principal
                   ON principal.project_id = proyecto.id AND principal.is_principal
            LEFT JOIN LATERAL (
                SELECT MIN(historial.created_at) AS primer_envio
                FROM project_status_history historial
                WHERE historial.project_id = proyecto.id AND historial.new_status = 'enviado'
            ) envio ON TRUE
            WHERE 1 = 1
            """;

    private final JdbcTemplate jdbcTemplate;

    public ExportacionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<FilaExportable> pagina(FiltroDeExportacion filtro, int limite, long desplazamiento) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                SELECT proyecto.code,
                       proyecto.title,
                       proyecto.status,
                       categoria.name AS categoria,
                       tipo.name AS tipo,
                       departamento.name AS departamento,
                       municipio.name AS municipio,
                       universidad.name AS universidad,
                       facultad.name AS facultad,
                       grupo.name AS grupo,
                       principal.author_name AS autor,
                       proyecto.year,
                       proyecto.created_at,
                       envio.primer_envio
                """ + ORIGEN + condiciones(filtro, argumentos)
                + " ORDER BY proyecto.id ASC LIMIT ? OFFSET ?";
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) -> new FilaExportable(
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("status"),
                fila.getString("categoria"),
                fila.getString("tipo"),
                fila.getString("departamento"),
                fila.getString("municipio"),
                fila.getString("universidad"),
                fila.getString("facultad"),
                fila.getString("grupo"),
                fila.getString("autor"),
                fila.getObject("year") instanceof Number ano ? ano.shortValue() : null,
                instante(fila.getTimestamp("created_at")),
                instante(fila.getTimestamp("primer_envio"))), argumentos.toArray());
    }

    private static String condiciones(FiltroDeExportacion filtro, List<Object> argumentos) {
        StringBuilder sql = new StringBuilder();
        if (filtro.estado() != null) {
            sql.append(" AND proyecto.status = ?");
            argumentos.add(filtro.estado().valorPersistido());
        }
        if (filtro.categoriaId() != null) {
            sql.append(" AND proyecto.category_id = ?");
            argumentos.add(filtro.categoriaId());
        }
        if (filtro.grupoId() != null) {
            sql.append(" AND proyecto.group_id = ?");
            argumentos.add(filtro.grupoId());
        }
        if (filtro.texto() != null && !filtro.texto().isBlank()) {
            sql.append(" AND (lower(proyecto.title) LIKE ? OR lower(proyecto.code) LIKE ?)");
            String patron = "%" + filtro.texto().strip().toLowerCase() + "%";
            argumentos.add(patron);
            argumentos.add(patron);
        }
        return sql.toString();
    }

    private static Instant instante(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }

    /** Una fila del CSV. El correo del autor no está aquí a propósito. */
    public record FilaExportable(
            String codigo, String titulo, String estado, String categoria, String tipo,
            String departamento, String municipio, String universidad, String facultad,
            String grupo, String autor, Short ano, Instant creadoEl, Instant recibidoEl) {
    }
}
