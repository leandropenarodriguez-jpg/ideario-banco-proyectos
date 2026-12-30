package com.ideario.banco.publicrepo.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Repositorio público (RF-022, RF-023, RN-006, RN-010).
 *
 * <p>Es la primera superficie anónima del sistema: lo que se comprueba aquí no
 * es que funcione, sino que <em>no</em> exponga lo que no debe.
 */
class RepositorioPublicoApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    /**
     * El servicio que siembra los ODS del perfil demo. Se construye a mano
     * porque su bean solo existe con ese perfil activo, y lo que interesa aquí
     * es **su lógica**, que es la que decide qué queda validado.
     */
    private com.ideario.banco.ods.service.DatosDemoDeOdsService datosDeOds;

    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        datosDeOds = new com.ideario.banco.ods.service.DatosDemoDeOdsService(jdbcTemplate);
    }

    /**
     * La contribución ODS **validada** sale a la cara pública.
     *
     * <p>Se siembra por el mismo servicio que usa el perfil demo y no con SQL
     * propio. El primer intento insertó el evento de validación a mano y la
     * vista siguió sin dar la declaración por validada: lo que la valida no es
     * que exista el evento, sino que **cada contribución tenga su resultado**
     * en `project_sdg_validation_results`. Replicar esa regla en la prueba
     * habría sido probar mi copia de la regla, no la regla.
     */
    @Test
    void elListadoPublicoLlevaLaContribucionOdsValidada() throws Exception {
        publicado("PRY-2026-0100", "Publicado con ODS validados");
        Long proyectoId = jdbcTemplate.queryForObject(
                "SELECT id FROM projects WHERE code = ?", Long.class, "PRY-2026-0100");

        long declaracionId = datosDeOds.asegurarDeclaracionHumana(
                proyectoId, autorId, "Medio Ambiente", "Calidad del agua", Instant.now());
        Long revisionId = jdbcTemplate.queryForObject("""
                INSERT INTO project_reviews (project_id, reviewer_id, decision, reviewed_at)
                VALUES (?, ?, 'aprobado', CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, proyectoId, autorId);
        datosDeOds.asegurarValidacionHumanaEnRevision(declaracionId, revisionId, Instant.now());

        mockMvc.perform(get("/api/v1/publico/proyectos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ods.length()").value(2))
                .andExpect(jsonPath("$.content[0].ods[0].nombre").isNotEmpty())
                .andExpect(jsonPath("$.content[0].ods[0].color").isNotEmpty());
    }

    @Test
    void elListadoPublicoNoLlevaLaContribucionSinValidar() throws Exception {
        publicado("PRY-2026-0101", "Publicado con ODS sin validar");
        declararOds("PRY-2026-0101", false, 4);

        mockMvc.perform(get("/api/v1/publico/proyectos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ods.length()").value(0));
    }

    /**
     * La ficha dice lo mismo que la tarjeta.
     *
     * <p>Faltaba: el listado llevaba los ODS y al abrir el proyecto
     * desaparecían, así que la misma pantalla afirmaba dos cosas distintas del
     * mismo proyecto según dónde se mirara.
     */
    @Test
    void laFichaPublicaLlevaLaMismaContribucionOdsQueElListado() throws Exception {
        publicado("PRY-2026-0103", "Publicado con ODS en la ficha");
        Long proyectoId = jdbcTemplate.queryForObject(
                "SELECT id FROM projects WHERE code = ?", Long.class, "PRY-2026-0103");

        long declaracionId = datosDeOds.asegurarDeclaracionHumana(
                proyectoId, autorId, "Medio Ambiente", "Calidad del agua", Instant.now());
        Long revisionId = jdbcTemplate.queryForObject("""
                INSERT INTO project_reviews (project_id, reviewer_id, decision, reviewed_at)
                VALUES (?, ?, 'aprobado', CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, proyectoId, autorId);
        datosDeOds.asegurarValidacionHumanaEnRevision(declaracionId, revisionId, Instant.now());

        mockMvc.perform(get("/api/v1/publico/proyectos/PRY-2026-0103"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ods.length()").value(2))
                .andExpect(jsonPath("$.ods[0].numero").isNumber())
                .andExpect(jsonPath("$.ods[0].nombre").isNotEmpty())
                .andExpect(jsonPath("$.ods[0].color").isNotEmpty());
    }

    /** Lo que no está validado tampoco aparece al abrir el proyecto. */
    @Test
    void laFichaPublicaNoLlevaLaContribucionSinValidar() throws Exception {
        publicado("PRY-2026-0104", "Ficha con ODS sin validar");
        declararOds("PRY-2026-0104", false, 4);

        mockMvc.perform(get("/api/v1/publico/proyectos/PRY-2026-0104"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ods").isArray())
                .andExpect(jsonPath("$.ods.length()").value(0));
    }

    /** Un proyecto sin ODS devuelve la lista vacía, nunca nula. */
    @Test
    void unProyectoSinOdsDevuelveLaListaVacia() throws Exception {
        publicado("PRY-2026-0102", "Publicado sin ODS");

        mockMvc.perform(get("/api/v1/publico/proyectos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ods").isArray())
                .andExpect(jsonPath("$.content[0].ods.length()").value(0));
    }

    /**
     * Declara una contribución ODS y, opcionalmente, la valida.
     *
     * <p>Se escribe con SQL directo y no por la API porque la validación entra
     * por el flujo de revisión, que no es lo que esta clase prueba.
     */
    private void declararOds(String codigo, boolean validada, int... numerosOds) {
        Long proyectoId = jdbcTemplate.queryForObject(
                "SELECT id FROM projects WHERE code = ?", Long.class, codigo);
        Long declaracionId = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_declarations (project_id, declared_by, version, created_at)
                VALUES (?, ?, 1, CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, proyectoId, autorId);
        // Una sola declaración con todas sus contribuciones: la tabla exige que
        // la versión sea única por proyecto, así que declarar dos veces sería
        // versionar, no añadir.
        for (int numeroOds : numerosOds) {
            jdbcTemplate.update("""
                    INSERT INTO project_sdg_contributions
                        (declaration_id, sdg_number, contribution, primary_contribution, automated)
                    VALUES (?, ?, 'Contribución de prueba', FALSE, FALSE)
                    """, declaracionId, numeroOds);
        }
        if (validada) {
            // El evento cuelga de la publicación, no de una fecha suelta: la
            // tabla exige que venga de una revisión o de un hito del historial,
            // que es lo que impide inventar una validación sin origen.
            Long publicacionId = jdbcTemplate.queryForObject("""
                    INSERT INTO project_status_history
                        (project_id, changed_by, previous_status, new_status, created_at)
                    VALUES (?, ?, 'aprobado', 'publicado', CURRENT_TIMESTAMP)
                    RETURNING id
                    """, Long.class, proyectoId, autorId);
            jdbcTemplate.update("""
                    INSERT INTO project_sdg_validation_events
                        (declaration_id, project_id, publication_history_id)
                    VALUES (?, ?, ?)
                    """, declaracionId, proyectoId, publicacionId);
        }
    }

    // ----- Qué se ve y qué no ------------------------------------------------

    @Test
    void unAnonimoSoloVeLoPublicado() throws Exception {
        publicado("PRY-2026-0001", "Publicado y consentido");
        datos.crearProyecto("PRY-2026-0002", "Solo aprobado", autorId, "aprobado");
        datos.crearProyecto("PRY-2026-0003", "Borrador del autor", autorId, "borrador");
        datos.crearProyecto("PRY-2026-0004", "Enviado sin decidir", autorId, "enviado");

        mockMvc.perform(get("/api/v1/publico/proyectos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-2026-0001"));
    }

    @Test
    void unPublicadoSinConsentimientoNoAparece() throws Exception {
        // Publicado pero sin la fila de consentimiento: RN-006 exige las dos
        // condiciones, no solo el estado.
        datos.crearProyecto("PRY-2026-0001", "Sin permiso del autor", autorId, "publicado");

        mockMvc.perform(get("/api/v1/publico/proyectos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void ningunaRespuestaPublicaLlevaCorreos() throws Exception {
        publicado("PRY-2026-0001", "Publicado");

        String listado = mockMvc.perform(get("/api/v1/publico/proyectos"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String detalle = mockMvc.perform(get("/api/v1/publico/proyectos/PRY-2026-0001"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(listado).doesNotContain(AUTOR).doesNotContain("@");
        assertThat(detalle).doesNotContain(AUTOR).doesNotContain("@");
    }

    @Test
    void elDetallePublicoIdentificaPorCodigoYNoPorIdInterno() throws Exception {
        long proyectoId = publicado("PRY-2026-0001", "Publicado");

        mockMvc.perform(get("/api/v1/publico/proyectos/PRY-2026-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("PRY-2026-0001"))
                .andExpect(jsonPath("$.autor").value("Laura Meza"))
                .andExpect(jsonPath("$.id").doesNotExist());

        // El identificador interno no sirve como clave pública.
        mockMvc.perform(get("/api/v1/publico/proyectos/" + proyectoId))
                .andExpect(status().isNotFound());
    }

    @Test
    void elDetalleDeUnProyectoNoPublicadoEsCuatrocientosCuatro() throws Exception {
        datos.crearProyecto("PRY-2026-0002", "Solo aprobado", autorId, "aprobado");

        mockMvc.perform(get("/api/v1/publico/proyectos/PRY-2026-0002"))
                .andExpect(status().isNotFound());
    }

    // ----- Adjuntos ----------------------------------------------------------

    @Test
    void unAdjuntoPrivadoNoSeDescargaPorLaRutaPublica() throws Exception {
        long proyectoId = publicado("PRY-2026-0001", "Publicado");
        long privado = adjunto(proyectoId, "interno.pdf", false, false);

        mockMvc.perform(get("/api/v1/publico/adjuntos/" + privado + "/contenido"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAdjuntoEliminadoNoSeDescargaAunqueFueraPublico() throws Exception {
        long proyectoId = publicado("PRY-2026-0001", "Publicado");
        long borrado = adjunto(proyectoId, "retirado.pdf", true, true);

        mockMvc.perform(get("/api/v1/publico/adjuntos/" + borrado + "/contenido"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAdjuntoDeUnProyectoNoPublicadoNoSeDescarga() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0002", "Aprobado", autorId, "aprobado");
        long publico = adjunto(proyectoId, "documento.pdf", true, false);

        mockMvc.perform(get("/api/v1/publico/adjuntos/" + publico + "/contenido"))
                .andExpect(status().isNotFound());
    }

    // ----- Listado -----------------------------------------------------------

    @Test
    void elTamanoDePaginaSeAcotaAunqueSePidaMas() throws Exception {
        publicado("PRY-2026-0001", "Publicado");

        mockMvc.perform(get("/api/v1/publico/proyectos").param("size", "5000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(50));
    }

    @Test
    void unCampoDeOrdenDesconocidoNoLlegaALaConsulta() throws Exception {
        publicado("PRY-2026-0001", "Publicado");

        // Si el orden se concatenara sin validar, esto sería inyección en el
        // ORDER BY. Se cae a la ordenación por defecto.
        mockMvc.perform(get("/api/v1/publico/proyectos")
                        .param("orden", "(SELECT 1); DROP TABLE projects; --"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void elListadoFiltraPorCategoria() throws Exception {
        publicado("PRY-2026-0001", "Publicado");
        Long otraCategoria = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug <> 'ing' LIMIT 1", Long.class);

        mockMvc.perform(get("/api/v1/publico/proyectos")
                        .param("categoriaId", String.valueOf(otraCategoria)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    // ----- Catálogos de los filtros -----------------------------------------

    @Test
    void losFiltrosSeLeenSinSesionYSoloTraenLoQueTieneAlgoPublicado() throws Exception {
        // Sin ellos el repositorio abierto no puede poblar sus desplegables, y
        // el 401 del interceptor echaría al visitante a la pantalla de acceso.
        publicado("PRY-2026-0001", "Publicado");

        mockMvc.perform(get("/api/v1/publico/filtros"))
                .andExpect(status().isOk())
                // Solo la categoría del único proyecto publicado, no las seis.
                .andExpect(jsonPath("$.categorias.length()").value(1))
                .andExpect(jsonPath("$.categorias[0].nombre").value("Ingeniería y Tecnología"))
                .andExpect(jsonPath("$.tipos.length()").value(1))
                .andExpect(jsonPath("$.anos.length()").value(1))
                .andExpect(jsonPath("$.anos[0].nombre").value("2026"))
                .andExpect(jsonPath("$.departamentos.length()").value(1))
                .andExpect(jsonPath("$.municipios.length()").value(1))
                .andExpect(jsonPath("$.municipios[0].nombre").value("Santa Marta"));
    }

    @Test
    void elCatalogoDeAdministracionSigueCerrado() throws Exception {
        // Abrir los filtros del repositorio no abre la administración del
        // catálogo, que es otra cosa y tiene otra audiencia.
        mockMvc.perform(get("/api/v1/catalogos/categorias"))
                .andExpect(status().isUnauthorized());
    }

    // ----- Utilidades --------------------------------------------------------

    /** Proyecto publicado y con consentimiento otorgado, que es lo que se expone. */
    private long publicado(String codigo, String titulo) {
        long id = datos.crearProyecto(codigo, titulo, autorId, "publicado");
        datos.otorgarConsentimiento(id, autorId);
        return id;
    }

    private long adjunto(long proyectoId, String nombre, boolean publico, boolean eliminado) {
        Instant ahora = Instant.now().minus(Duration.ofDays(1));
        // `deleted_by` y `deleted_at` van siempre juntos: lo exige un CHECK.
        return jdbcTemplate.queryForObject("""
                INSERT INTO attachments (project_id, uploaded_by, original_name, stored_name,
                                         content_type, size, is_public, deleted_at, deleted_by,
                                         created_at, updated_at)
                VALUES (?, ?, ?, ?, 'application/pdf', 1024, ?, ?, ?, ?, ?)
                RETURNING id
                """, Long.class, proyectoId, autorId, nombre,
                java.util.UUID.randomUUID().toString(), publico,
                eliminado ? Timestamp.from(ahora) : null,
                eliminado ? autorId : null,
                Timestamp.from(ahora), Timestamp.from(ahora));
    }
}
