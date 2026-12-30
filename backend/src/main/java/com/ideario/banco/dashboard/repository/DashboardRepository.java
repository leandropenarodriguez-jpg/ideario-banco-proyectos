package com.ideario.banco.dashboard.repository;

import com.ideario.banco.dashboard.repository.FilasDelResumen.Actividad;
import com.ideario.banco.dashboard.repository.FilasDelResumen.ConteoDeCategoria;
import com.ideario.banco.dashboard.repository.FilasDelResumen.ConteoDeEstado;
import com.ideario.banco.dashboard.repository.FilasDelResumen.EnvioMensual;
import com.ideario.banco.dashboard.repository.FilasDelResumen.ProyectoReciente;
import com.ideario.banco.dashboard.repository.FilasDelResumen.Totales;
import java.sql.Timestamp;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lecturas agregadas del panel.
 *
 * <p>Todo conteo se resuelve con {@code GROUP BY} en PostgreSQL y todo listado
 * lleva su {@code LIMIT} dentro de la consulta: traer los proyectos a memoria
 * para contarlos en Java sería lineal en el volumen de la base y la primera vía
 * de agotamiento de memoria del sistema.
 */
@Repository
public class DashboardRepository {

    private final JdbcTemplate jdbcTemplate;

    public DashboardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ConteoDeEstado> conteoPorEstado() {
        return jdbcTemplate.query(
                "SELECT status, COUNT(*) AS total FROM projects GROUP BY status",
                (fila, numero) -> new ConteoDeEstado(fila.getString("status"), fila.getInt("total")));
    }

    /**
     * Solo se devuelven las categorías con al menos un proyecto: una barra en
     * cero no aporta información y el degradado del frontend codifica magnitud.
     */
    public List<ConteoDeCategoria> conteoPorCategoria() {
        return jdbcTemplate.query(
                """
                SELECT categoria.slug, categoria.name, COUNT(proyecto.id) AS total
                FROM categories categoria
                JOIN projects proyecto ON proyecto.category_id = categoria.id
                GROUP BY categoria.id, categoria.slug, categoria.name
                ORDER BY total DESC, categoria.name ASC
                """,
                (fila, numero) -> new ConteoDeCategoria(
                        fila.getString("slug"), fila.getString("name"), fila.getInt("total")));
    }

    public Totales totales() {
        return jdbcTemplate.queryForObject(
                """
                SELECT
                    (SELECT COUNT(*) FROM projects) AS proyectos,
                    (SELECT COUNT(*) FROM projects
                      WHERE created_at >= date_trunc('month', CURRENT_TIMESTAMP)) AS proyectos_del_mes,
                    (SELECT COUNT(*) FROM users) AS usuarios,
                    (SELECT COUNT(*)
                       FROM users usuario
                       JOIN user_roles asignacion ON asignacion.user_id = usuario.id
                       JOIN roles rol ON rol.id = asignacion.role_id
                      WHERE rol.name = 'PROFESOR'
                        AND usuario.account_status = 'pendiente') AS profesores_pendientes
                """,
                (fila, numero) -> new Totales(
                        fila.getInt("proyectos"),
                        fila.getInt("proyectos_del_mes"),
                        fila.getInt("usuarios"),
                        fila.getInt("profesores_pendientes")));
    }

    /**
     * Doce meses continuos aunque algún mes no tenga envíos: la serie se genera
     * en SQL con {@code generate_series} y se cruza con el historial, de modo
     * que los huecos llegan en cero y el gráfico no se deforma.
     */
    public List<EnvioMensual> enviosDeLosUltimosDoceMeses() {
        return jdbcTemplate.query(
                """
                WITH meses AS (
                    SELECT generate_series(
                        date_trunc('month', (CURRENT_TIMESTAMP AT TIME ZONE 'UTC')) - INTERVAL '11 months',
                        date_trunc('month', (CURRENT_TIMESTAMP AT TIME ZONE 'UTC')),
                        INTERVAL '1 month') AS inicio
                )
                SELECT mes.inicio, COUNT(historial.id) AS total
                FROM meses mes
                LEFT JOIN project_status_history historial
                       ON historial.new_status = 'enviado'
                      AND date_trunc('month', (historial.created_at AT TIME ZONE 'UTC')) = mes.inicio
                GROUP BY mes.inicio
                ORDER BY mes.inicio
                """,
                (fila, numero) -> new EnvioMensual(
                        fila.getTimestamp("inicio").toLocalDateTime().toLocalDate(),
                        fila.getInt("total")));
    }

    public List<Actividad> actividadReciente(int limite) {
        return jdbcTemplate.query(
                """
                (
                    SELECT 'h-' || historial.id AS id,
                           CASE historial.new_status
                               WHEN 'enviado'   THEN 'envio'
                               WHEN 'aprobado'  THEN 'aprobacion'
                               WHEN 'devuelto'  THEN 'devolucion'
                               WHEN 'rechazado' THEN 'rechazo'
                               WHEN 'publicado' THEN 'publicacion'
                           END AS tipo,
                           proyecto.title AS titulo_proyecto,
                           proyecto.code AS codigo_proyecto,
                           autor.full_name AS actor,
                           historial.created_at AS fecha
                    FROM project_status_history historial
                    JOIN projects proyecto ON proyecto.id = historial.project_id
                    JOIN users autor ON autor.id = historial.changed_by
                    WHERE historial.new_status IN ('enviado', 'aprobado', 'devuelto', 'rechazado', 'publicado')
                )
                UNION ALL
                (
                    SELECT 'u-' || usuario.id, 'usuario', NULL, NULL, usuario.full_name, usuario.created_at
                    FROM users usuario
                )
                UNION ALL
                (
                    SELECT 'a-' || adjunto.id, 'documento', proyecto.title, proyecto.code,
                           autor.full_name, adjunto.created_at
                    FROM attachments adjunto
                    JOIN projects proyecto ON proyecto.id = adjunto.project_id
                    JOIN users autor ON autor.id = adjunto.uploaded_by
                    WHERE adjunto.deleted_at IS NULL
                )
                ORDER BY fecha DESC
                LIMIT ?
                """,
                (fila, numero) -> new Actividad(
                        fila.getString("id"),
                        fila.getString("tipo"),
                        fila.getString("titulo_proyecto"),
                        fila.getString("codigo_proyecto"),
                        fila.getString("actor"),
                        instante(fila.getTimestamp("fecha"))),
                limite);
    }

    /**
     * Los últimos proyectos <strong>publicados</strong>.
     *
     * <p>Antes esta consulta no filtraba por estado y ordenaba por la fecha del
     * primer envío. Eso metía en la lista borradores que nadie había enviado,
     * con su fecha de creación presentada como si fuera de recepción: el panel
     * decía «últimos recibidos» y enseñaba algo que no se había recibido, y de
     * paso exponía al administrador trabajo que su autor aún no había decidido
     * mostrar.
     *
     * <p>{@code publicadoEl} sale del historial y se toma el
     * <strong>último</strong> paso a {@code publicado}, no el primero: un
     * proyecto que se despublica y se vuelve a publicar cuenta por la vez
     * vigente. Si por lo que fuera no hubiera historial, se cae a
     * {@code updated_at}, que es lo más cercano que hay.
     */
    public List<ProyectoReciente> proyectosRecientes(int limite) {
        return jdbcTemplate.query(
                """
                SELECT proyecto.id,
                       proyecto.code,
                       proyecto.title,
                       categoria.name AS categoria,
                       departamento.name AS departamento,
                       municipio.name AS municipio,
                       proyecto.status,
                       principal.user_id AS autor_id,
                       principal.author_name AS autor_nombre,
                       rol_autor.name AS autor_rol,
                       COALESCE(publicacion.ultima_publicacion, proyecto.updated_at)
                           AS publicado_el
                FROM projects proyecto
                LEFT JOIN categories categoria ON categoria.id = proyecto.category_id
                LEFT JOIN municipalities municipio ON municipio.id = proyecto.municipality_id
                LEFT JOIN departments departamento ON departamento.id = municipio.department_id
                LEFT JOIN project_authors principal
                       ON principal.project_id = proyecto.id AND principal.is_principal
                LEFT JOIN LATERAL (
                    SELECT rol.name
                    FROM user_roles asignacion
                    JOIN roles rol ON rol.id = asignacion.role_id
                    WHERE asignacion.user_id = principal.user_id
                    ORDER BY rol.name
                    LIMIT 1
                ) rol_autor ON TRUE
                LEFT JOIN LATERAL (
                    SELECT MAX(historial.created_at) AS ultima_publicacion
                    FROM project_status_history historial
                    WHERE historial.project_id = proyecto.id
                      AND historial.new_status = 'publicado'
                ) publicacion ON TRUE
                WHERE proyecto.status = 'publicado'
                ORDER BY publicado_el DESC
                LIMIT ?
                """,
                (fila, numero) -> new ProyectoReciente(
                        fila.getLong("id"),
                        fila.getString("code"),
                        fila.getString("title"),
                        fila.getString("categoria"),
                        fila.getString("departamento"),
                        fila.getString("municipio"),
                        fila.getString("status"),
                        (Long) fila.getObject("autor_id"),
                        fila.getString("autor_nombre"),
                        fila.getString("autor_rol"),
                        instante(fila.getTimestamp("publicado_el"))),
                limite);
    }

    private static java.time.Instant instante(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }
}
