package com.ideario.banco.user.repository;

import java.sql.Timestamp;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Listado de cuentas para la pantalla de gestión.
 *
 * <p>Consulta propia con JDBC porque cruza `users`, `user_roles`, `roles` y
 * `profiles`, y lo que se necesita es una fila plana, no un grafo de entidades.
 * Resolverlo con JPA traería la entidad completa —con el hash dentro— para
 * descartar casi todo.
 *
 * <p>Los filtros van parametrizados; ni un solo valor se concatena.
 */
@Repository
public class DirectorioDeCuentasRepository {

    private static final String SELECCION = """
            SELECT usuario.id, usuario.full_name, usuario.email, rol.name AS rol,
                   usuario.account_status, usuario.active, usuario.suspension,
                   usuario.superadmin, perfil.institution, perfil.academic_program,
                   usuario.created_at
            FROM users usuario
            JOIN user_roles asignacion ON asignacion.user_id = usuario.id
            JOIN roles rol ON rol.id = asignacion.role_id
            LEFT JOIN profiles perfil ON perfil.user_id = usuario.id
            """;

    /**
     * Los profesores pendientes van primero: son lo único de esta pantalla que
     * espera una acción, y hacer que el usuario los busque con un filtro
     * convierte una cola de trabajo en una lista de consulta.
     */
    private static final String ORDEN = """
            ORDER BY (usuario.account_status = 'pendiente') DESC,
                     usuario.created_at DESC, usuario.id DESC
            """;

    private final JdbcTemplate jdbcTemplate;

    public DirectorioDeCuentasRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<FilaDeCuenta> buscar(
            String rol, String estadoCuenta, String suspension, String texto,
            int limite, int desplazamiento) {

        return jdbcTemplate.query(
                SELECCION + condiciones() + ORDEN + " LIMIT ? OFFSET ?",
                (fila, numero) -> new FilaDeCuenta(
                        fila.getLong("id"),
                        fila.getString("full_name"),
                        fila.getString("email"),
                        fila.getString("rol"),
                        fila.getString("account_status"),
                        fila.getBoolean("active"),
                        fila.getString("suspension"),
                        fila.getBoolean("superadmin"),
                        fila.getString("institution"),
                        fila.getString("academic_program"),
                        instante(fila.getTimestamp("created_at"))),
                rol, rol, estadoCuenta, estadoCuenta, suspension, suspension,
                patron(texto), patron(texto), patron(texto), limite, desplazamiento);
    }

    /**
     * Profesores activos, aprobados y sin suspensión, disponibles para recibir
     * proyectos de estudiantes como tutores. Acotado a 200 filas (RNF §6.3) y
     * sin proyectar el correo (RN-010).
     */
    public List<com.ideario.banco.user.service.TutorDisponible> listarProfesoresVigentes() {
        String consulta = """
                SELECT usuario.id, usuario.full_name, perfil.institution, perfil.academic_program
                FROM users usuario
                JOIN user_roles asignacion ON asignacion.user_id = usuario.id
                JOIN roles rol ON rol.id = asignacion.role_id
                LEFT JOIN profiles perfil ON perfil.user_id = usuario.id
                WHERE rol.name = 'PROFESOR'
                  AND usuario.active
                  AND usuario.account_status = 'aprobada'
                  AND usuario.suspension = 'ninguna'
                ORDER BY lower(usuario.full_name) ASC, usuario.id ASC
                LIMIT 200
                """;
        return jdbcTemplate.query(consulta, (fila, numero) ->
                new com.ideario.banco.user.service.TutorDisponible(
                        fila.getLong("id"),
                        fila.getString("full_name"),
                        fila.getString("institution"),
                        fila.getString("academic_program")));
    }

    public long contar(String rol, String estadoCuenta, String suspension, String texto) {
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users usuario "
                        + "JOIN user_roles asignacion ON asignacion.user_id = usuario.id "
                        + "JOIN roles rol ON rol.id = asignacion.role_id "
                        + condiciones(),
                Long.class,
                rol, rol, estadoCuenta, estadoCuenta, suspension, suspension,
                patron(texto), patron(texto), patron(texto));
        return total == null ? 0 : total;
    }

    /** Cada filtro se ignora cuando llega nulo, sin construir el SQL a trozos. */
    private static String condiciones() {
        return """
                WHERE (CAST(? AS VARCHAR) IS NULL OR rol.name = ?)
                  AND (CAST(? AS VARCHAR) IS NULL OR usuario.account_status = ?)
                  AND (CAST(? AS VARCHAR) IS NULL OR usuario.suspension = ?)
                  AND (CAST(? AS VARCHAR) IS NULL
                       OR usuario.full_name ILIKE ? OR usuario.email ILIKE ?)
                """;
    }

    private static String patron(String texto) {
        return texto == null || texto.isBlank() ? null : "%" + texto.strip() + "%";
    }

    private static java.time.Instant instante(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }
}
