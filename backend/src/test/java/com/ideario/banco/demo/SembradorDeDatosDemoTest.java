package com.ideario.banco.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.shared.storage.AlmacenamientoObjetos;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;

/**
 * Verifica el sembrador contra PostgreSQL y MinIO reales.
 *
 * <p>El sembrador es un {@code ApplicationRunner}: se ejecuta solo al levantar
 * el contexto con el perfil `demo`. Las pruebas comprueban ese primer sembrado
 * y luego lo invocan una segunda vez para demostrar la idempotencia.
 */
@SpringBootTest
@ActiveProfiles("demo")
class SembradorDeDatosDemoTest {

    private static final String CLAVE_MINIO = "ideario-demo-test";
    private static final String BUCKET = "ideario-proyectos-test";

    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.14-bookworm")
                    .withDatabaseName("ideario_demo")
                    .withUsername("ideario_demo")
                    .withPassword("ideario_demo_password");

    private static final GenericContainer<?> MINIO =
            new GenericContainer<>("docker.io/pgsty/silo:RELEASE.2026-12-26T00-00-00Z")
                    .withCommand("server", "/data")
                    .withEnv("MINIO_ROOT_USER", CLAVE_MINIO)
                    .withEnv("MINIO_ROOT_PASSWORD", CLAVE_MINIO)
                    .withExposedPorts(9000)
                    .waitingFor(Wait.forHttp("/minio/health/live").forPort(9000));

    static {
        POSTGRES.start();
        MINIO.start();
        crearBucket();
    }

    /** El bucket tiene que existir antes de que el contexto arranque y siembre. */
    private static void crearBucket() {
        try (S3Client cliente = S3Client.builder()
                .endpointOverride(URI.create(
                        "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000)))
                .region(Region.US_EAST_1)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(CLAVE_MINIO, CLAVE_MINIO)))
                .forcePathStyle(true)
                .build()) {
            cliente.createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());
        }
    }

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", POSTGRES::getUsername);
        registro.add("spring.datasource.password", POSTGRES::getPassword);
        registro.add("app.security.jwt.secret",
                () -> "test-jwt-secret-0123456789-0123456789-0123456789");
        registro.add("app.storage.endpoint",
                () -> "http://" + MINIO.getHost() + ":" + MINIO.getMappedPort(9000));
        registro.add("app.storage.region", () -> "us-east-1");
        registro.add("app.storage.bucket", () -> BUCKET);
        registro.add("app.storage.access-key", () -> CLAVE_MINIO);
        registro.add("app.storage.secret-key", () -> CLAVE_MINIO);
        registro.add("app.storage.path-style-access", () -> "true");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SembradorDeDatosDemo sembrador;

    @Autowired
    private S3Client s3Client;

    @Autowired
    private AlmacenamientoObjetos almacenamiento;

    @Test
    void siembraElAdministradorLosAutoresYLosProyectos() {
        // Los autores, el administrador de demostración y los dos propietarios
        // que completan la figura de nivel superior (bloque 1.F).
        // Autores + Adriana + los dos propietarios + el administrador sin marca.
        assertThat(contar("SELECT COUNT(*) FROM users"))
                .isEqualTo(DatosDemo.AUTORES.size() + 2 + DatosDemo.PROPIETARIOS.size());
        assertThat(contar("SELECT COUNT(*) FROM projects")).isEqualTo(DatosDemo.PROYECTOS.size());

        assertThat(contar("""
                SELECT COUNT(*) FROM users usuario
                JOIN user_roles asignacion ON asignacion.user_id = usuario.id
                JOIN roles rol ON rol.id = asignacion.role_id
                WHERE rol.name = 'ADMINISTRADOR'
                """)).isEqualTo(2 + DatosDemo.PROPIETARIOS.size());

        assertThat(contar("SELECT COUNT(*) FROM users WHERE account_status = 'pendiente'"))
                .isEqualTo(2);
    }

    /** Y un administrador SIN la marca, para poder ver la diferencia. */
    @Test
    void siembraUnAdministradorNormalSinLaMarca() {
        assertThat(contar("""
                SELECT COUNT(*) FROM users WHERE email = '%s' AND NOT superadmin
                """.formatted(DatosDemo.CORREO_ADMINISTRADOR_NORMAL))).isEqualTo(1);
    }

    /** Bloque 1.F: los propietarios del software son exactamente tres. */
    @Test
    void siembraTresAdministradoresDeNivelSuperior() {
        assertThat(contar("SELECT COUNT(*) FROM users WHERE superadmin")).isEqualTo(3);
        assertThat(contar(
                "SELECT COUNT(*) FROM users WHERE superadmin AND superadmin_granted_at IS NULL"))
                .isZero();
    }

    @Test
    void cubreLosOchoEstadosDelCicloDeVida() {
        Map<String, Integer> porEstado = jdbcTemplate.query(
                "SELECT status, COUNT(*) AS total FROM projects GROUP BY status",
                resultado -> {
                    Map<String, Integer> conteos = new java.util.HashMap<>();
                    while (resultado.next()) {
                        conteos.put(resultado.getString("status"), resultado.getInt("total"));
                    }
                    return conteos;
                });

        assertThat(porEstado).containsOnlyKeys(
                "borrador", "enviado", "en_revision", "devuelto",
                "aprobado", "publicado", "rechazado", "archivado");
        assertThat(porEstado.values()).allMatch(total -> total > 0);
    }

    /** Un panel con historial incoherente no sirve para probar nada. */
    @Test
    void elHistorialDeEstadosEsCoherenteConElEstadoActual() {
        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE NOT EXISTS (
                    SELECT 1 FROM project_status_history historial
                    WHERE historial.project_id = proyecto.id AND historial.previous_status IS NULL)
                """)).as("todo proyecto arranca con una transición inicial a borrador").isZero();

        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE proyecto.status <> (
                    SELECT historial.new_status FROM project_status_history historial
                    WHERE historial.project_id = proyecto.id
                    ORDER BY historial.created_at DESC, historial.id DESC LIMIT 1)
                """)).as("el último asiento del historial coincide con el estado actual").isZero();

        assertThat(contar("""
                SELECT COUNT(*) FROM (
                    SELECT project_id,
                           created_at,
                           LAG(created_at) OVER (PARTITION BY project_id ORDER BY id) AS anterior
                    FROM project_status_history) recorrido
                WHERE anterior IS NOT NULL AND created_at <= anterior
                """)).as("las fechas del historial son estrictamente crecientes").isZero();
    }

    @Test
    void cadaProyectoTieneExactamenteUnAutorPrincipal() {
        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE (SELECT COUNT(*) FROM project_authors autor
                       WHERE autor.project_id = proyecto.id AND autor.is_principal) <> 1
                """)).isZero();
    }

    @Test
    void reparteLosPublicadosEnMunicipiosYCentrosPobladosDiferentes() {
        assertThat(contar("""
                SELECT COUNT(*) FROM project_locations ubicacion
                JOIN projects proyecto ON proyecto.id = ubicacion.project_id
                WHERE proyecto.status = 'publicado'
                """)).isEqualTo(32);

        assertThat(contar("""
                SELECT COUNT(*) FROM (
                    SELECT proyecto.id
                    FROM projects proyecto
                    LEFT JOIN project_locations ubicacion ON ubicacion.project_id = proyecto.id
                    WHERE proyecto.status = 'publicado'
                    GROUP BY proyecto.id
                    HAVING COUNT(ubicacion.id) <> 4
                ) incompleto
                """)).as("cada proyecto publicado tiene cuatro gotas de prueba").isZero();

        assertThat(contar("""
                SELECT COUNT(DISTINCT ubicacion.municipality_id)
                FROM project_locations ubicacion
                JOIN projects proyecto ON proyecto.id = ubicacion.project_id
                WHERE proyecto.status = 'publicado'
                """)).isEqualTo(28);

        assertThat(contar("""
                SELECT COUNT(DISTINCT municipio.department_id)
                FROM project_locations ubicacion
                JOIN projects proyecto ON proyecto.id = ubicacion.project_id
                JOIN municipalities municipio ON municipio.id = ubicacion.municipality_id
                WHERE proyecto.status = 'publicado'
                """)).isEqualTo(4);

        assertThat(contar("""
                SELECT COUNT(*) FROM project_locations ubicacion
                JOIN projects proyecto ON proyecto.id = ubicacion.project_id
                WHERE proyecto.status = 'publicado'
                  AND (ubicacion.populated_center IS NULL
                       OR NOT ubicacion.is_affected_population
                       OR NOT ubicacion.is_target_population)
                """)).isZero();
    }

    @Test
    void todosLosProyectosDeclaranOdsHumanosYLosAprobadosQuedanValidados() {
        assertThat(contar("SELECT COUNT(*) FROM project_sdg_declarations"))
                .isEqualTo(DatosDemo.PROYECTOS.size());
        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE NOT EXISTS (
                    SELECT 1 FROM project_sdg_declarations declaracion
                    WHERE declaracion.project_id = proyecto.id
                      AND declaracion.superseded_at IS NULL)
                """)).isZero();
        assertThat(contar("""
                SELECT COUNT(*) FROM project_sdg_contributions
                WHERE automated OR analysis_id IS NOT NULL
                """)).as("las declaraciones demo representan una decisión humana").isZero();
        assertThat(contar("""
                SELECT COUNT(*) FROM project_sdg_declarations declaracion
                WHERE (SELECT COUNT(*) FROM project_sdg_contributions contribucion
                       WHERE contribucion.declaration_id = declaracion.id
                         AND contribucion.primary_contribution) <> 1
                """)).isZero();
        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE proyecto.status IN ('aprobado', 'publicado')
                  AND NOT EXISTS (
                    SELECT 1
                    FROM project_sdg_declarations declaracion
                    JOIN project_sdg_validation_events evento
                      ON evento.declaration_id = declaracion.id
                    JOIN project_sdg_validation_results resultado
                      ON resultado.validation_event_id = evento.id
                    WHERE declaracion.project_id = proyecto.id
                      AND resultado.result = 'validada')
                """)).isZero();
    }

    @Test
    void losDevueltosYRechazadosTienenObservacionYRevision() {
        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE proyecto.status IN ('devuelto', 'rechazado')
                  AND NOT EXISTS (SELECT 1 FROM project_observations observacion
                                  WHERE observacion.project_id = proyecto.id)
                """)).isZero();

        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE proyecto.status IN ('devuelto', 'rechazado', 'aprobado', 'publicado')
                  AND NOT EXISTS (SELECT 1 FROM project_reviews revision
                                  WHERE revision.project_id = proyecto.id)
                """)).isZero();
    }

    /** RN-006: no se publica sin consentimiento aceptado. */
    @Test
    void losPublicadosTienenConsentimientoAceptado() {
        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE proyecto.status = 'publicado'
                  AND NOT EXISTS (SELECT 1 FROM publication_consents consentimiento
                                  WHERE consentimiento.project_id = proyecto.id
                                    AND consentimiento.accepted)
                """)).isZero();
    }

    @Test
    void losAdjuntosExistenEnElAlmacenamientoYSonPdfReales() {
        Integer adjuntos = contar("SELECT COUNT(*) FROM attachments");
        assertThat(adjuntos).isGreaterThanOrEqualTo(15);

        List<String> claves = jdbcTemplate.queryForList(
                "SELECT stored_name FROM attachments ORDER BY id", String.class);
        assertThat(claves).allSatisfy(clave -> assertThat(almacenamiento.existe(clave)).isTrue());

        int objetosEnBucket = s3Client.listObjectsV2(
                ListObjectsV2Request.builder().bucket(BUCKET).build()).keyCount();
        assertThat(objetosEnBucket).isEqualTo(adjuntos);

        // La clave interna es un UUID, nunca el nombre que escribió el usuario.
        assertThat(claves).allSatisfy(clave -> assertThat(clave).doesNotContain(".pdf"));
        assertThat(contar("SELECT COUNT(*) FROM attachments WHERE size <= 0")).isZero();
    }

    @Test
    void siembraLaTaxonomiaYAnclaTodosLosProyectosAUnGrupo() {
        assertThat(contar("SELECT COUNT(*) FROM universities")).isEqualTo(1);
        assertThat(contar("SELECT COUNT(*) FROM universities WHERE acronym = 'UNIMAGDALENA'"))
                .isEqualTo(1);
        assertThat(contar("SELECT COUNT(*) FROM faculties")).isGreaterThanOrEqualTo(6);
        assertThat(contar("SELECT COUNT(*) FROM academic_groups")).isGreaterThanOrEqualTo(8);

        assertThat(contar("SELECT COUNT(*) FROM projects WHERE group_id IS NULL")).isZero();

        // Todos los proyectos pertenecen a grupos académicos de la Universidad del Magdalena.
        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                JOIN academic_groups grupo ON grupo.id = proyecto.group_id
                JOIN subjects asignatura ON asignatura.id = grupo.subject_id
                JOIN faculties facultad ON facultad.id = asignatura.faculty_id
                JOIN universities universidad ON universidad.id = facultad.university_id
                WHERE universidad.acronym <> 'UNIMAGDALENA'
                """)).isZero();

        assertThat(contar("""
                SELECT COUNT(*) FROM profiles
                WHERE institution IS NOT NULL AND institution <> 'Universidad del Magdalena'
                """)).isZero();

        // Todos los estudiantes demo quedan vinculados a su docente a cargo en el perfil.
        assertThat(contar("""
                SELECT COUNT(*) FROM profiles perfil
                JOIN user_roles asignacion ON asignacion.user_id = perfil.user_id
                JOIN roles rol ON rol.id = asignacion.role_id
                WHERE rol.name = 'ESTUDIANTE' AND perfil.tutor_id IS NULL
                """)).isZero();
    }

    @Test
    void ejecutarloDeNuevoNoDuplicaNada() {
        Map<String, Integer> antes = conteosDeTodasLasTablas();

        sembrador.run(null);

        assertThat(conteosDeTodasLasTablas()).isEqualTo(antes);
        assertThat(contar("SELECT COUNT(*) FROM projects WHERE group_id IS NULL")).isZero();
    }

    /**
     * El reanclaje de fechas corre en cada arranque sobre una base ya sembrada,
     * que es justo el caso que el primer sembrado no ejerce. Reanclar mal deja
     * asientos fuera de orden —un `en_revision` fechado antes que su propio
     * envío— y el historial del proyecto se lee al revés en pantalla.
     */
    @Test
    void reanclarVariasVecesNoDesordenaElHistorial() {
        sembrador.run(null);
        sembrador.run(null);

        assertThat(contar("""
                SELECT COUNT(*) FROM (
                    SELECT created_at,
                           LAG(created_at) OVER (PARTITION BY project_id ORDER BY id) AS anterior
                    FROM project_status_history) recorrido
                WHERE anterior IS NOT NULL AND created_at < anterior
                """))
                .as("ningún asiento queda fechado antes que el anterior del mismo proyecto")
                .isZero();

        assertThat(contar("""
                SELECT COUNT(*) FROM projects proyecto
                WHERE proyecto.status <> (
                    SELECT historial.new_status FROM project_status_history historial
                    WHERE historial.project_id = proyecto.id
                    ORDER BY historial.created_at DESC, historial.id DESC LIMIT 1)
                """))
                .as("el último asiento sigue coincidiendo con el estado actual")
                .isZero();

        assertThat(contar("""
                SELECT COUNT(*) FROM project_status_history WHERE created_at > CURRENT_TIMESTAMP
                """))
                .as("ningún asiento queda fechado en el futuro")
                .isZero();
    }

    private Map<String, Integer> conteosDeTodasLasTablas() {
        return Map.ofEntries(
                Map.entry("users", contar("SELECT COUNT(*) FROM users")),
                Map.entry("projects", contar("SELECT COUNT(*) FROM projects")),
                Map.entry("project_authors", contar("SELECT COUNT(*) FROM project_authors")),
                Map.entry("project_status_history",
                        contar("SELECT COUNT(*) FROM project_status_history")),
                Map.entry("project_observations",
                        contar("SELECT COUNT(*) FROM project_observations")),
                Map.entry("project_reviews", contar("SELECT COUNT(*) FROM project_reviews")),
                Map.entry("project_sdg_declarations",
                        contar("SELECT COUNT(*) FROM project_sdg_declarations")),
                Map.entry("project_sdg_contributions",
                        contar("SELECT COUNT(*) FROM project_sdg_contributions")),
                Map.entry("project_sdg_validation_events",
                        contar("SELECT COUNT(*) FROM project_sdg_validation_events")),
                Map.entry("project_sdg_validation_results",
                        contar("SELECT COUNT(*) FROM project_sdg_validation_results")),
                Map.entry("publication_consents",
                        contar("SELECT COUNT(*) FROM publication_consents")),
                Map.entry("attachments", contar("SELECT COUNT(*) FROM attachments")),
                Map.entry("profiles", contar("SELECT COUNT(*) FROM profiles")),
                Map.entry("user_roles", contar("SELECT COUNT(*) FROM user_roles")),
                Map.entry("universities", contar("SELECT COUNT(*) FROM universities")),
                Map.entry("faculties", contar("SELECT COUNT(*) FROM faculties")),
                Map.entry("subjects", contar("SELECT COUNT(*) FROM subjects")),
                Map.entry("academic_groups", contar("SELECT COUNT(*) FROM academic_groups")),
                Map.entry("taxonomy_imports", contar("SELECT COUNT(*) FROM taxonomy_imports")));
    }

    private Integer contar(String consulta) {
        return jdbcTemplate.queryForObject(consulta, Integer.class);
    }
}
