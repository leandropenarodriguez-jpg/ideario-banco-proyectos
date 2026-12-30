package com.ideario.banco.ods;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Verifica la transición de datos legados, que una base recién creada no ejerce. */
@Testcontainers
class MigracionOdsTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.14-bookworm")
                    .withDatabaseName("ideario_migracion_ods")
                    .withUsername("ideario_test")
                    .withPassword("ideario_test_password");

    @Test
    void soloElLegadoEditableQuedaObligadoAlAplicarV15() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("14"))
                .load()
                .migrate();

        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
        Long autorId = jdbc.queryForObject("""
                INSERT INTO users (
                    email, full_name, password_hash, active, account_status,
                    approved_at, created_at, updated_at)
                VALUES ('legado@ideario.co', 'Autor legado', 'hash', TRUE, 'aprobada',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class);
        for (String estado : new String[]{"borrador", "devuelto", "enviado", "aprobado"}) {
            jdbc.update("""
                    INSERT INTO projects (
                        code, owner_id, status, created_at, updated_at)
                    VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """, "PRY-LEGADO-" + estado, autorId, estado);
        }

        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();

        Map<String, Boolean> obligatoriedad = jdbc.query("""
                SELECT status, sdg_declaration_required FROM projects ORDER BY status
                """, resultado -> {
            Map<String, Boolean> filas = new java.util.HashMap<>();
            while (resultado.next()) {
                filas.put(resultado.getString("status"),
                        resultado.getBoolean("sdg_declaration_required"));
            }
            return filas;
        });
        assertThat(obligatoriedad).containsExactlyInAnyOrderEntriesOf(Map.of(
                "borrador", false,
                "devuelto", false,
                "enviado", false,
                "aprobado", false));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM sustainable_development_goals", Integer.class))
                .isEqualTo(17);
    }
}
