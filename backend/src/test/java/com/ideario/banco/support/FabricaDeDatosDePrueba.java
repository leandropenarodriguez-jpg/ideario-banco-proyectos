package com.ideario.banco.support;

import com.ideario.banco.user.domain.RoleName;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Inserta el mínimo necesario para las pruebas de API. Escribe con SQL para
 * poder fijar estados de cuenta y fechas que el dominio no permite construir
 * directamente (cuenta rechazada, historial en el pasado).
 */
public class FabricaDeDatosDePrueba {

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public FabricaDeDatosDePrueba(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    /** Deja la base sin datos de negocio, respetando el orden de las claves foráneas. */
    public void limpiar() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE attachment_extracted_text, user_notifications, export_audit_log,
                    refresh_tokens, project_status_history, project_observations,
                    project_reviews, project_analyses, publication_consents, attachments,
                    notifications, project_authors, projects, profiles, user_consents,
                    user_roles, users, taxonomy_imports, academic_groups, subjects,
                    faculties, universities
                RESTART IDENTITY CASCADE
                """);

        // `analysis_settings` referencia a `faculties` y a `users`, así que el
        // CASCADE se la lleva por delante junto con el ajuste global que sembró
        // la V12. Se repone para que el punto de partida de cada prueba sea el
        // de una base recién migrada: el sistema arranca en manual.
        jdbcTemplate.update(
                "INSERT INTO analysis_settings (faculty_id, mode) VALUES (NULL, 'manual')");
    }

    public long crearUsuario(
            String correo, String nombre, String password, RoleName rol,
            boolean activo, String estadoCuenta) {

        Instant ahora = Instant.now().minus(Duration.ofDays(30));
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO users (email, full_name, password_hash, active, account_status,
                                   approved_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """,
                Long.class, correo, nombre, passwordEncoder.encode(password), activo, estadoCuenta,
                "pendiente".equals(estadoCuenta) ? null : Timestamp.from(ahora),
                Timestamp.from(ahora), Timestamp.from(ahora));

        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id, created_at, updated_at)
                SELECT ?, id, ?, ? FROM roles WHERE name = ?
                """, id, Timestamp.from(ahora), Timestamp.from(ahora), rol.name());
        return id;
    }

    /** Consentimiento de publicación ya otorgado, que es lo que RN-006 exige para publicar. */
    public void otorgarConsentimiento(long proyectoId, long usuarioId) {
        Instant ahora = Instant.now().minus(Duration.ofDays(2));
        jdbcTemplate.update("""
                INSERT INTO publication_consents (project_id, accepted_by, accepted,
                                                  consent_version, created_at, updated_at)
                VALUES (?, ?, TRUE, 'tratamiento-datos-v1', ?, ?)
                """, proyectoId, usuarioId, Timestamp.from(ahora), Timestamp.from(ahora));
    }

    public long crearGrupoAcademico(boolean activo) {
        Long universidadId = jdbcTemplate.queryForObject("""
                INSERT INTO universities (municipality_id, name, acronym, active)
                VALUES ((SELECT id FROM municipalities WHERE dane_code = '47001'),
                        'Universidad del Magdalena', 'UNIMAG-PRUEBA', TRUE)
                RETURNING id
                """, Long.class);
        Long facultadId = jdbcTemplate.queryForObject("""
                INSERT INTO faculties (university_id, name, code, active)
                VALUES (?, 'Facultad de Ingeniería', 'ING', TRUE) RETURNING id
                """, Long.class, universidadId);
        Long asignaturaId = jdbcTemplate.queryForObject("""
                INSERT INTO subjects (faculty_id, name, code, active)
                VALUES (?, 'Proyecto de Grado I', 'ING-401', TRUE) RETURNING id
                """, Long.class, facultadId);
        return jdbcTemplate.queryForObject("""
                INSERT INTO academic_groups (subject_id, name, code, term, active)
                VALUES (?, 'Grupo 1', 'G1', '2026-1', ?) RETURNING id
                """, Long.class, asignaturaId, activo);
    }

    /** Proyecto con su autor principal y su historial completo hasta el estado pedido. */
    public long crearProyecto(String codigo, String titulo, long propietarioId, String estado) {
        return crearProyecto(codigo, titulo, propietarioId, estado, 19);
    }

    /**
     * Variante que fija cuántos días lleva enviado el proyecto. La bandeja ordena
     * por antigüedad del primer envío, así que sin poder separar esas fechas no
     * se puede comprobar el orden.
     */
    public long crearProyecto(
            String codigo, String titulo, long propietarioId, String estado, int diasDesdeElEnvio) {
        Instant creado = Instant.now().minus(Duration.ofDays(diasDesdeElEnvio + 1L));
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO projects (code, title, category_id, project_type_id, owner_id,
                                      municipality_id, status, year, sdg_declaration_required,
                                      created_at, updated_at)
                VALUES (?, ?,
                        (SELECT id FROM categories WHERE slug = 'ing'),
                        (SELECT id FROM project_types WHERE name = 'investigación'),
                        ?,
                        (SELECT id FROM municipalities WHERE dane_code = '47001'),
                        ?, 2026, FALSE, ?, ?)
                RETURNING id
                """,
                Long.class, codigo, titulo, propietarioId, estado,
                Timestamp.from(creado), Timestamp.from(creado));

        jdbcTemplate.update("""
                INSERT INTO project_authors (project_id, user_id, author_name, is_principal,
                                             created_at, updated_at)
                SELECT ?, ?, full_name, TRUE, ?, ? FROM users WHERE id = ?
                """, id, propietarioId, Timestamp.from(creado), Timestamp.from(creado), propietarioId);

        jdbcTemplate.update("""
                INSERT INTO project_status_history (project_id, changed_by, previous_status,
                                                    new_status, created_at, updated_at)
                VALUES (?, ?, NULL, 'borrador', ?, ?)
                """, id, propietarioId, Timestamp.from(creado), Timestamp.from(creado));

        if (!"borrador".equals(estado)) {
            Instant enviado = creado.plus(Duration.ofDays(1));
            jdbcTemplate.update("""
                    INSERT INTO project_status_history (project_id, changed_by, previous_status,
                                                        new_status, created_at, updated_at)
                    VALUES (?, ?, 'borrador', 'enviado', ?, ?)
                    """, id, propietarioId, Timestamp.from(enviado), Timestamp.from(enviado));
        }
        return id;
    }
}
