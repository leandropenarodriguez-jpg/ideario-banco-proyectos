package com.ideario.banco.review.repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Cola de trabajo del administrador.
 *
 * <p>La bandeja tiene origen propio y no se deriva de ningún otro listado: el
 * panel la calculaba filtrando los diez proyectos más recientes, y bastaba con
 * que ninguno de esos diez estuviera pendiente para que la insignia dijera «9»
 * y la lista dijera «al día».
 */
@Repository
public class BandejaRepository {

    /** Estados que esperan una decisión del administrador. */
    private static final String PENDIENTES = "('enviado', 'en_revision')";

    private static final String ORIGEN = """
            FROM projects proyecto
            LEFT JOIN categories categoria ON categoria.id = proyecto.category_id
            LEFT JOIN academic_groups grupo ON grupo.id = proyecto.group_id
            LEFT JOIN subjects asignatura ON asignatura.id = grupo.subject_id
            LEFT JOIN faculties facultad ON facultad.id = asignatura.faculty_id
            LEFT JOIN project_authors principal
                   ON principal.project_id = proyecto.id AND principal.is_principal
            LEFT JOIN LATERAL (
                SELECT MIN(historial.created_at) AS primer_envio
                FROM project_status_history historial
                WHERE historial.project_id = proyecto.id
                  AND historial.new_status = 'enviado'
            ) envio ON TRUE
            WHERE proyecto.status IN """ + PENDIENTES;

    private final JdbcTemplate jdbcTemplate;

    public BandejaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Orden por antigüedad del primer envío: lo que más lleva esperando va
     * primero, que es el criterio con el que se despacha una cola de trabajo.
     */
    public List<FilaDeBandeja> pendientes(FiltroDeBandeja filtro, int limite, long desplazamiento) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                SELECT proyecto.id,
                       proyecto.code,
                       proyecto.title,
                       proyecto.status,
                       principal.author_name AS autor,
                       grupo.name AS grupo,
                       facultad.name AS facultad,
                       categoria.name AS categoria,
                       COALESCE(envio.primer_envio, proyecto.created_at) AS recibido_el,
                       (SELECT COUNT(*) FROM attachments adjunto
                         WHERE adjunto.project_id = proyecto.id
                           AND adjunto.deleted_at IS NULL) AS adjuntos
                """ + ORIGEN + condiciones(filtro, argumentos) + """
                 ORDER BY recibido_el ASC, proyecto.id ASC
                 LIMIT ? OFFSET ?
                """;
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) -> new FilaDeBandeja(
                fila.getLong("id"),
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("status"),
                fila.getString("autor"),
                fila.getString("grupo"),
                fila.getString("facultad"),
                fila.getString("categoria"),
                instante(fila.getTimestamp("recibido_el")),
                fila.getInt("adjuntos")), argumentos.toArray());
    }

    public long total(FiltroDeBandeja filtro) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = "SELECT COUNT(*) " + ORIGEN + condiciones(filtro, argumentos);
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0L : total;
    }

    /**
     * Condiciones opcionales acumuladas con parámetros posicionales. Nunca se
     * concatena un valor en el SQL: solo se añaden marcadores (AGENTS.md §4).
     */
    private static String condiciones(FiltroDeBandeja filtro, List<Object> argumentos) {
        StringBuilder sql = new StringBuilder();
        if (filtro.estado() != null) {
            sql.append(" AND proyecto.status = ?");
            argumentos.add(filtro.estado().valorPersistido());
        }
        if (filtro.categoriaId() != null) {
            sql.append(" AND proyecto.category_id = ?");
            argumentos.add(filtro.categoriaId());
        }
        if (filtro.facultadId() != null) {
            sql.append(" AND facultad.id = ?");
            argumentos.add(filtro.facultadId());
        }
        if (filtro.grupoId() != null) {
            sql.append(" AND proyecto.group_id = ?");
            argumentos.add(filtro.grupoId());
        }
        if (filtro.tutorId() != null) {
            sql.append(" AND proyecto.tutor_id = ? AND proyecto.owner_id <> ?");
            argumentos.add(filtro.tutorId());
            argumentos.add(filtro.tutorId());
        }
        return sql.toString();
    }

    private static java.time.Instant instante(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }
}
