package com.ideario.banco.review.repository;

import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Historial y observaciones con el nombre de quien actuó.
 *
 * <p>Se leen con SQL porque ambas listas cruzan a {@code users} para resolver el
 * autor, y navegar entidades produciría una consulta por fila.
 */
@Repository
public class HistorialRepository {

    private final JdbcTemplate jdbcTemplate;

    public HistorialRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<FilaDeHistorial> historialDe(Long proyectoId) {
        return jdbcTemplate.query("""
                SELECT historial.previous_status,
                       historial.new_status,
                       historial.created_at,
                       historial.automated,
                       historial.self_reviewed,
                       autor.full_name AS autor,
                       revertidor.full_name AS revertida_por,
                       historial.reversion_reason
                FROM project_status_history historial
                LEFT JOIN users autor ON autor.id = historial.changed_by
                LEFT JOIN users revertidor ON revertidor.id = historial.reverted_decision_by
                WHERE historial.project_id = ?
                ORDER BY historial.created_at ASC, historial.id ASC
                """,
                (fila, numero) -> new FilaDeHistorial(
                        fila.getString("previous_status"),
                        fila.getString("new_status"),
                        fila.getString("autor"),
                        fila.getBoolean("automated"),
                        fila.getBoolean("self_reviewed"),
                        fila.getString("revertida_por"),
                        fila.getString("reversion_reason"),
                        fila.getTimestamp("created_at").toInstant()),
                proyectoId);
    }

    /**
     * Todas las decisiones que alguien tomó sobre un proyecto suyo, de todos los
     * proyectos y en orden inverso.
     *
     * <p>Es la vista que hace útil la marca. Guardarla y no poder listarla
     * dejaría el control a medias: para encontrar una autorrevisión habría que
     * sospechar antes de qué proyecto mirar, y entonces solo se descubre lo que
     * ya se busca.
     */
    public List<FilaDeAutorrevision> autorrevisiones(int limite) {
        return jdbcTemplate.query("""
                SELECT revision.project_id,
                       revision.decision,
                       revision.reviewed_at,
                       revision.automated,
                       proyecto.code,
                       proyecto.title,
                       revisor.full_name AS revisor
                FROM project_reviews revision
                JOIN projects proyecto ON proyecto.id = revision.project_id
                LEFT JOIN users revisor ON revisor.id = revision.reviewer_id
                WHERE revision.self_reviewed
                ORDER BY revision.reviewed_at DESC, revision.id DESC
                LIMIT ?
                """,
                (fila, numero) -> new FilaDeAutorrevision(
                        fila.getLong("project_id"),
                        fila.getString("code"),
                        fila.getString("title"),
                        fila.getString("decision"),
                        fila.getString("revisor"),
                        fila.getBoolean("automated"),
                        fila.getTimestamp("reviewed_at").toInstant()),
                limite);
    }

    public List<FilaDeObservacion> observacionesDe(Long proyectoId) {
        return jdbcTemplate.query("""
                SELECT observacion.id,
                       observacion.content,
                       observacion.created_at,
                       autor.full_name AS autor
                FROM project_observations observacion
                LEFT JOIN users autor ON autor.id = observacion.author_id
                WHERE observacion.project_id = ?
                ORDER BY observacion.created_at ASC, observacion.id ASC
                """,
                (fila, numero) -> new FilaDeObservacion(
                        fila.getLong("id"),
                        fila.getString("content"),
                        fila.getString("autor"),
                        fila.getTimestamp("created_at").toInstant()),
                proyectoId);
    }

    /**
     * @param automatica si el movimiento lo decidió el análisis. Viaja hasta la
     *                   respuesta porque una decisión automática tiene que
     *                   distinguirse de una humana <em>al leer el historial</em>,
     *                   que es donde se revisa; guardarla y no mostrarla dejaría
     *                   el nombre del administrador firmando lo que no leyó.
     */
    public record FilaDeHistorial(
            String estadoAnterior, String estadoNuevo, String autor,
            boolean automatica, boolean autorrevision, String revertidaPor,
            String motivoReversion, Instant fecha) {
    }

    public record FilaDeObservacion(long id, String contenido, String autor, Instant fecha) {
    }

    /**
     * Una decisión que alguien tomó sobre un proyecto del que es autor. Lleva el
     * código y el título para que la lista se entienda sin abrir cada proyecto.
     */
    public record FilaDeAutorrevision(
            long proyectoId, String codigo, String titulo, String decision,
            String revisor, boolean automatica, Instant fecha) {
    }
}
