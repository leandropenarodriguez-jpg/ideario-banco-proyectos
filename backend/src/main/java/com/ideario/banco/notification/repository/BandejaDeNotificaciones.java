package com.ideario.banco.notification.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Listado de notificaciones con lo mínimo para pintarlas y enlazarlas.
 *
 * <p>Se lee con SQL porque cada fila cruza a `projects` y a `users` solo para
 * resolver un nombre: navegar entidades produciría una consulta por fila y la
 * campana se abre en cada carga de página.
 */
@Repository
public class BandejaDeNotificaciones {

    private final JdbcTemplate jdbcTemplate;

    public BandejaDeNotificaciones(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** El destinatario va en la consulta; aquí no llega nada ajeno. */
    public List<FilaDeNotificacion> de(Long destinatarioId, int limite, long desplazamiento) {
        return jdbcTemplate.query("""
                SELECT aviso.id,
                       aviso.type,
                       aviso.project_id,
                       aviso.target_user_id,
                       aviso.read_at,
                       aviso.created_at,
                       proyecto.code AS codigo_proyecto,
                       proyecto.title AS titulo_proyecto,
                       cuenta.full_name AS nombre_cuenta
                FROM user_notifications aviso
                LEFT JOIN projects proyecto ON proyecto.id = aviso.project_id
                LEFT JOIN users cuenta ON cuenta.id = aviso.target_user_id
                WHERE aviso.recipient_id = ?
                ORDER BY aviso.created_at DESC, aviso.id DESC
                LIMIT ? OFFSET ?
                """,
                (fila, numero) -> new FilaDeNotificacion(
                        fila.getLong("id"),
                        fila.getString("type"),
                        (Long) fila.getObject("project_id"),
                        (Long) fila.getObject("target_user_id"),
                        fila.getString("codigo_proyecto"),
                        fila.getString("titulo_proyecto"),
                        fila.getString("nombre_cuenta"),
                        fila.getTimestamp("read_at") != null,
                        instante(fila.getTimestamp("created_at"))),
                destinatarioId, limite, desplazamiento);
    }

    public long total(Long destinatarioId) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_notifications WHERE recipient_id = ?",
                Long.class, destinatarioId);
        return total == null ? 0L : total;
    }

    private static Instant instante(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }

    public record FilaDeNotificacion(
            long id,
            String tipo,
            Long proyectoId,
            Long cuentaId,
            String codigoProyecto,
            String tituloProyecto,
            String nombreCuenta,
            boolean leida,
            Instant fecha) {
    }
}
