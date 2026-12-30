package com.ideario.banco;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InfrastructureIntegrationTest {

    private static final List<String> BUSINESS_TABLES = List.of(
            "users", "roles", "user_roles", "profiles", "categories", "project_types",
            "departments", "municipalities", "projects", "project_authors",
            "project_status_history", "project_observations", "project_reviews",
            "project_analyses", "attachments", "publication_consents", "notifications",
            // V4: sesión revocable. No está en el E-R de 17 tablas porque el
            // modelo no previó el token de refresco que exige AGENTS.md §4.
            "refresh_tokens",
            // V5: jerarquía académica del bloque 1.C y evidencia de sus cargas.
            "universities", "faculties", "subjects", "academic_groups", "taxonomy_imports",
            // V7: consentimientos aceptados al crear la cuenta. `publication_consents`
            // es por proyecto y solo cubre la publicación; la Ley 1581 exige poder
            // acreditar también los del registro, con la versión del texto aceptado.
            "user_consents",
            // V8: bitácora de operaciones sobre cuentas. La marca de nivel
            // superior y la suspensión son columnas de `users`, no tablas.
            "account_audit_log",
            // V10: registro de exportaciones. Va aparte de `account_audit_log`
            // porque aquella exige una cuenta objetivo y una exportación no la
            // tiene: se lleva un conjunto de filas, no actúa sobre alguien.
            "export_audit_log",
            // V11: avisos dentro del sistema. Aparte de `notifications`, que es
            // la cola del correo: comparten disparador y no implementación,
            // porque una se envía y se reintenta y la otra se lee.
            "user_notifications",
            // V12: cimientos del motor de análisis. El modo va en tabla propia
            // y no en `faculties` porque es política del sistema, no un atributo
            // de la facultad; el texto extraído se cachea para no reprocesar los
            // documentos en cada reanálisis.
            "analysis_settings", "attachment_extracted_text",
            // V15: catálogo cerrado, declaración versionada y validación ODS
            // enlazada al mismo flujo de revisión/publicación del proyecto.
            "sustainable_development_goals", "project_sdg_declarations",
            "project_sdg_contributions", "project_sdg_validation_events",
            "project_sdg_validation_results",
            // V16: las lecturas territoriales cruzan módulos únicamente por
            // vistas escalares; la aplicabilidad ODS tiene una sola definición.
            "territorial_project_read", "territorial_account_read",
            "territorial_public_attachment_read", "applicable_sdg_validation_event_read",
            "territorial_sdg_declaration_read",
            "territorial_validated_sdg_contribution_read",
            // V18: las seis regiones del país, de las que ahora cuelga cada
            // departamento. Va en tabla y no como catálogo declarado en el código
            // porque es un dato de la plataforma: se respalda y se relaciona como
            // cualquier otro, y habilitar una región nueva no debe recompilar nada.
            "regions",
            // V24: un proyecto se aplica en varios municipios, que es lo que pide
            // el soporte MGA. Va en tabla y no en más columnas de `projects`
            // porque la cardinalidad es de uno a muchos y cada ubicación lleva sus
            // propios atributos (centro poblado, resguardo, población objetivo).
            "project_locations",
            // V26: la frontera de lectura territorial. Une las ubicaciones
            // explícitas con el municipio principal de los proyectos que todavía
            // no se han migrado al modelo múltiple, así que mapa e indicadores
            // consultan una sola forma y no dos según la antigüedad del proyecto.
            "territorial_project_location_read",
            // V30: la cadena de valor de la MGA, que es el diferenciador
            // convertido en dato. Los objetivos específicos dejan de ser una
            // lista de texto y pasan a tener identidad, que es lo único que
            // permite colgarles un producto y verificar la cadena sin IA.
            "project_problem_causes", "project_problem_effects",
            "project_specific_objectives", "project_products",
            "project_activities", "project_indicators");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16.14-bookworm")
            .withDatabaseName("ideario_test")
            .withUsername("ideario_test")
            .withPassword("ideario_test_password");

    @DynamicPropertySource
    static void configureApplication(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.security.jwt.secret",
                () -> "test-jwt-secret-0123456789-0123456789-0123456789");
        registry.add("app.storage.endpoint", () -> "http://localhost:9000");
        registry.add("app.storage.region", () -> "us-east-1");
        registry.add("app.storage.bucket", () -> "ideario-proyectos-test");
        registry.add("app.storage.access-key", () -> "test-access-key");
        registry.add("app.storage.secret-key", () -> "test-secret-key");
        registry.add("app.storage.path-style-access", () -> "true");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    @Test
    void appliesMigrationsAndValidatesTheCompleteSchema() {
        List<String> tables = jdbcTemplate.queryForList(
                """
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name <> 'flyway_schema_history'
                ORDER BY table_name
                """,
                String.class);

        assertThat(tables).containsExactlyInAnyOrderElementsOf(BUSINESS_TABLES);

        List<String> foundationalMigrations = jdbcTemplate.queryForList(
                """
                SELECT version
                FROM flyway_schema_history
                WHERE success AND version IN ('1', '2')
                ORDER BY installed_rank
                """,
                String.class);
        assertThat(foundationalMigrations).containsExactly("1", "2");

        Integer foreignKeys = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.table_constraints
                WHERE constraint_schema = 'public'
                  AND constraint_type = 'FOREIGN KEY'
                """,
                Integer.class);
        Integer restrictiveForeignKeys = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.referential_constraints
                WHERE constraint_schema = 'public'
                  AND delete_rule = 'RESTRICT'
                """,
                Integer.class);
        assertThat(foreignKeys).isGreaterThanOrEqualTo(23);
        assertThat(restrictiveForeignKeys).isEqualTo(foreignKeys);

        Integer foreignKeysWithoutIndex = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM pg_constraint foreign_key
                WHERE foreign_key.contype = 'f'
                  AND foreign_key.connamespace = 'public'::regnamespace
                  AND NOT EXISTS (
                    SELECT 1
                    FROM pg_index table_index
                    WHERE table_index.indrelid = foreign_key.conrelid
                      AND table_index.indisvalid
                      AND table_index.indkey[0] = foreign_key.conkey[1]
                      AND (
                        table_index.indpred IS NULL
                        OR pg_get_expr(table_index.indpred, table_index.indrelid) = format(
                          '(%I IS NOT NULL)',
                          (SELECT atributo.attname
                           FROM pg_attribute atributo
                           WHERE atributo.attrelid = foreign_key.conrelid
                             AND atributo.attnum = foreign_key.conkey[1]))
                      )
                  )
                """,
                Integer.class);
        assertThat(foreignKeysWithoutIndex).isZero();

        String indiceDeBandejas = jdbcTemplate.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE indexname = ?",
                String.class,
                "idx_projects_owner_status_created");
        assertThat(indiceDeBandejas)
                .contains("(owner_id, status, created_at DESC, id DESC)");

        Integer requiredAuditColumns = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name IN (
                    'users', 'roles', 'user_roles', 'profiles', 'categories', 'project_types',
                    'departments', 'municipalities', 'projects', 'project_authors',
                    'project_status_history', 'project_observations', 'project_reviews',
                    'project_analyses', 'attachments', 'publication_consents', 'notifications'
                  )
                  AND column_name IN ('created_at', 'updated_at')
                  AND is_nullable = 'NO'
                """,
                Integer.class);
        assertThat(requiredAuditColumns).isEqualTo(34);

        String resultJsonType = jdbcTemplate.queryForObject(
                """
                SELECT udt_name
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'project_analyses'
                  AND column_name = 'result_json'
                """,
                String.class);
        assertThat(resultJsonType).isEqualTo("jsonb");

        Integer storedNameUniqueConstraints = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.table_constraints constraint_info
                JOIN information_schema.key_column_usage column_info
                  ON column_info.constraint_schema = constraint_info.constraint_schema
                 AND column_info.constraint_name = constraint_info.constraint_name
                WHERE constraint_info.constraint_schema = 'public'
                  AND constraint_info.table_name = 'attachments'
                  AND constraint_info.constraint_type = 'UNIQUE'
                  AND column_info.column_name = 'stored_name'
                """,
                Integer.class);
        assertThat(storedNameUniqueConstraints).isEqualTo(1);

        String projectStatusConstraint = jdbcTemplate.queryForObject(
                """
                SELECT pg_get_constraintdef(oid)
                FROM pg_constraint
                WHERE conname = 'ck_projects_status'
                """,
                String.class);
        var matcher = Pattern.compile("'([a-z_]+)'").matcher(projectStatusConstraint);
        List<String> allowedStatuses = new ArrayList<>();
        while (matcher.find()) {
            allowedStatuses.add(matcher.group(1));
        }
        assertThat(allowedStatuses).containsExactlyInAnyOrder(
                "borrador", "enviado", "en_revision", "devuelto",
                "aprobado", "rechazado", "publicado", "archivado");

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class)).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM categories", Integer.class)).isEqualTo(6);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM project_types", Integer.class)).isEqualTo(5);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM departments", Integer.class)).isEqualTo(8);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM municipalities", Integer.class)).isEqualTo(197);
        assertThat(jdbcTemplate.queryForMap("""
                SELECT COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE latitude BETWEEN -90 AND 90) AS latitudes_validas,
                       COUNT(*) FILTER (WHERE longitude BETWEEN -180 AND 180) AS longitudes_validas
                FROM municipalities
                """)).containsEntry("total", 197L)
                .containsEntry("latitudes_validas", 197L)
                .containsEntry("longitudes_validas", 197L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sustainable_development_goals", Integer.class)).isEqualTo(17);
    }

    @Test
    void exposesOnlyAHealthyPublicActuatorEndpoint() {
        var response = restTemplate.getForEntity(
                "http://127.0.0.1:" + port + "/actuator/health", HealthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("UP");

        var protectedInfo = restTemplate.getForEntity(
                "http://127.0.0.1:" + port + "/actuator/info", String.class);
        assertThat(protectedInfo.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private record HealthResponse(String status) {
    }
}
