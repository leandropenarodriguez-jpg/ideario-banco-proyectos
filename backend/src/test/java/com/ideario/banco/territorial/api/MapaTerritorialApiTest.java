package com.ideario.banco.territorial.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class MapaTerritorialApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "admin.mapa@ideario.edu.co";
    private static final String AUTOR = "autor.mapa@ideario.edu.co";
    private static final String OTRO = "otro.mapa@ideario.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long adminId;
    private long autorId;
    private long otroId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Administradora Mapa", PASSWORD,
                RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Autora Mapa", PASSWORD,
                RoleName.ESTUDIANTE, true, "aprobada");
        otroId = datos.crearUsuario(
                OTRO, "Otro Autor", PASSWORD,
                RoleName.PROFESOR, true, "aprobada");
    }

    @Test
    void cadaAlcanceFiltraAntesDelGroupByYElRolDelTokenNoSobreviveAlCambioEnBase() throws Exception {
        publicado("PRY-MAPA-0001", "Visible", autorId);
        datos.crearProyecto("PRY-MAPA-0002", "Propio no publicado", autorId, "borrador");
        datos.crearProyecto("PRY-MAPA-0003", "Ajeno no publicado", otroId, "enviado");

        mockMvc.perform(get("/api/v1/mapa/municipios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(1))
                .andExpect(jsonPath("$.content[0].proyectos").value(1))
                .andExpect(jsonPath("$.content[0].municipio.id").isString())
                .andExpect(jsonPath("$.content[0].departamento.id").isString());

        mockMvc.perform(get("/api/v1/mapa/municipios")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(2))
                .andExpect(jsonPath("$.content[0].proyectos").value(2));

        String tokenAdmin = acceso(ADMIN);
        mockMvc.perform(get("/api/v1/mapa/municipios")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(3));

        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", adminId);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = 'ESTUDIANTE'
                """, adminId);

        // El token aún dice ADMINISTRADOR, pero la fila vigente ya no: solo
        // conserva el alcance público y sus proyectos propios (no tiene).
        mockMvc.perform(get("/api/v1/mapa/municipios")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(1));
    }

    @Test
    void elDetalleAjenoNoPublicableEs404YElAdministradorVigentePuedeLeerlo() throws Exception {
        datos.crearProyecto("PRY-MAPA-IDOR", "Ficha ajena", otroId, "borrador");

        mockMvc.perform(get("/api/v1/mapa/proyectos/PRY-MAPA-IDOR")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/mapa/proyectos/PRY-MAPA-IDOR")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("PRY-MAPA-IDOR"))
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.categoria.id").isString())
                .andExpect(jsonPath("$.ubicacion.municipio.id").isString())
                .andExpect(jsonPath("$.autor").value("Otro Autor"));
    }

    @Test
    void elProfesorVeEnElMapaLosProyectosDeSusEstudiantesPeroNoLosDeOtros() throws Exception {
        long otroEstudiante = datos.crearUsuario(
                "otro.est.mapa@unimagdalena.edu.co", "Otro Estudiante", PASSWORD,
                RoleName.ESTUDIANTE, true, "aprobada");
        long proyectoTutorado = datos.crearProyecto(
                "PRY-MAPA-TUTORADO", "Proyecto acompañado", autorId, "enviado");
        jdbcTemplate.update(
                "UPDATE projects SET tutor_id = ? WHERE id = ?", otroId, proyectoTutorado);
        datos.crearProyecto(
                "PRY-MAPA-AJENO", "Proyecto sin este tutor", otroEstudiante, "enviado");

        // El profesor ve su proyecto asignado y no el del estudiante ajeno.
        mockMvc.perform(get("/api/v1/mapa/municipios")
                        .header("Authorization", "Bearer " + acceso(OTRO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(1));

        mockMvc.perform(get("/api/v1/mapa/proyectos/PRY-MAPA-TUTORADO")
                        .header("Authorization", "Bearer " + acceso(OTRO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("PRY-MAPA-TUTORADO"))
                .andExpect(jsonPath("$.autorId").value(String.valueOf(autorId)))
                .andExpect(jsonPath("$.tutorId").value(String.valueOf(otroId)));

        mockMvc.perform(get("/api/v1/mapa/proyectos/PRY-MAPA-AJENO")
                        .header("Authorization", "Bearer " + acceso(OTRO)))
                .andExpect(status().isNotFound());
    }

    @Test
    void laConfiguracionDelMapaIncluyeLimitesInicialesDelCaribe() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/configuracion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.styleUrl").isNotEmpty())
                .andExpect(jsonPath("$.attribution").isNotEmpty())
                .andExpect(jsonPath("$.limitesIniciales.oeste").isNumber())
                .andExpect(jsonPath("$.limitesIniciales.sur").isNumber())
                .andExpect(jsonPath("$.limitesIniciales.este").isNumber())
                .andExpect(jsonPath("$.limitesIniciales.norte").isNumber());
    }

    @Test
    void laFichaPublicaExponeAdjuntosYContribucionesValidadasConIdsString() throws Exception {
        long proyecto = publicado("PRY-MAPA-FICHA", "Ficha pública", autorId);
        long declaracion = declararOds(proyecto, 11);
        validarDeclaracion(proyecto, declaracion);
        Long adjunto = jdbcTemplate.queryForObject("""
                INSERT INTO attachments
                    (project_id, uploaded_by, original_name, stored_name,
                     content_type, size, is_public)
                VALUES (?, ?, 'evidencia.pdf', 'mapa-evidencia.pdf',
                        'application/pdf', 2048, TRUE)
                RETURNING id
                """, Long.class, proyecto, autorId);

        mockMvc.perform(get("/api/v1/mapa/proyectos/PRY-MAPA-FICHA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.adjuntosPublicos[0].id").value(String.valueOf(adjunto)))
                .andExpect(jsonPath("$.adjuntosPublicos[0].contenidoUrl")
                        .value("/api/v1/publico/adjuntos/" + adjunto + "/contenido"))
                .andExpect(jsonPath("$.ods[0].numero").value(11))
                .andExpect(jsonPath("$.ods[0].nombre").isNotEmpty())
                .andExpect(jsonPath("$.ods[0].color").isNotEmpty())
                .andExpect(jsonPath("$.ods[0].principal").value(true))
                .andExpect(jsonPath("$.ods[0].origenAutomatico").value(false));
    }

    /**
     * La lista del mapa es la del repositorio público vista desde el territorio,
     * así que del mismo proyecto tiene que decir lo mismo. Faltaba: la ficha
     * llevaba sus ODS y la fila no, de modo que el mismo proyecto se veía más
     * pobre según por dónde se llegara a él.
     */
    @Test
    void laFilaDeResultadosLlevaLaMismaContribucionValidadaQueLaFicha() throws Exception {
        long proyecto = publicado("PRY-MAPA-FILA", "Fila con ODS", autorId);
        long declaracion = declararOds(proyecto, 13);
        validarDeclaracion(proyecto, declaracion);

        mockMvc.perform(get("/api/v1/mapa/proyectos").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.codigo == 'PRY-MAPA-FILA')].ods[0].numero")
                        .value(13))
                .andExpect(jsonPath("$.content[?(@.codigo == 'PRY-MAPA-FILA')].ods[0].nombre")
                        .isNotEmpty())
                .andExpect(jsonPath("$.content[?(@.codigo == 'PRY-MAPA-FILA')].ods[0].color")
                        .isNotEmpty());
    }

    /**
     * La portada de la fila sale del adjunto **público**, nunca de uno privado:
     * la cara autenticada del mapa lista proyectos sin publicar y ahí no hay
     * portada que enseñar. Sin esta regla, la lista del mapa filtraría el
     * nombre de un documento que su proyecto no ha autorizado.
     */
    @Test
    void laFilaDeResultadosPintaElAdjuntoPublicoYNuncaElPrivado() throws Exception {
        long conPortada = publicado("PRY-MAPA-DOC", "Fila con portada", autorId);
        jdbcTemplate.update("""
                INSERT INTO attachments
                    (project_id, uploaded_by, original_name, stored_name,
                     content_type, size, is_public)
                VALUES (?, ?, 'ficha-tecnica.pdf', 'mapa-portada.pdf',
                        'application/pdf', 4096, TRUE)
                """, conPortada, autorId);

        long soloPrivado = publicado("PRY-MAPA-DOC-PRIV", "Fila con adjunto privado", autorId);
        jdbcTemplate.update("""
                INSERT INTO attachments
                    (project_id, uploaded_by, original_name, stored_name,
                     content_type, size, is_public)
                VALUES (?, ?, 'reservado.pdf', 'mapa-reservado.pdf',
                        'application/pdf', 4096, FALSE)
                """, soloPrivado, autorId);

        mockMvc.perform(get("/api/v1/mapa/proyectos").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.codigo == 'PRY-MAPA-DOC')].documento.nombre")
                        .value("ficha-tecnica.pdf"))
                .andExpect(jsonPath("$.content[?(@.codigo == 'PRY-MAPA-DOC')].documento.id")
                        .isNotEmpty())
                // Sin adjunto público no hay portada: el filtro no encuentra nombre
                // que devolver porque `documento` viene nulo.
                .andExpect(jsonPath(
                        "$.content[?(@.codigo == 'PRY-MAPA-DOC-PRIV')].documento.nombre")
                        .isEmpty());
    }

    /** Lo declarado y no validado no llega a la fila, igual que no llega a la ficha. */
    @Test
    void laFilaDeResultadosNoLlevaLaContribucionSinValidar() throws Exception {
        long proyecto = publicado("PRY-MAPA-FILA-SV", "Fila sin validar", autorId);
        declararOds(proyecto, 6);

        mockMvc.perform(get("/api/v1/mapa/proyectos").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.codigo == 'PRY-MAPA-FILA-SV')].ods[0]")
                        .isEmpty());
    }

    @Test
    void losVolumenesBajosNoSePintanComoCalorYLosUmbralesSonAbsolutos() throws Exception {
        for (int i = 1; i <= 3; i++) {
            publicado("PRY-CALOR-%04d".formatted(i), "Punto " + i, autorId);
        }

        mockMvc.perform(get("/api/v1/mapa/municipios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicion.tipo").value("conteo_absoluto"))
                .andExpect(jsonPath("$.medicion.ajustadoPorPoblacion").value(false))
                .andExpect(jsonPath("$.medicion.ajustadoPorUniversidades").value(false))
                .andExpect(jsonPath("$.medicion.calorDisponible").value(false))
                .andExpect(jsonPath("$.medicion.razonNoDisponible").isNotEmpty())
                .andExpect(jsonPath("$.content[0].pesoCalor").value(0))
                .andExpect(jsonPath("$.content[0].representacion").value("conteo_puntual"));

        List<String> municipios = List.of("47001", "08001", "20001");
        for (int i = 4; i <= 20; i++) {
            long proyecto = publicado("PRY-CALOR-%04d".formatted(i), "Punto " + i, autorId);
            String dane = municipios.get(i % municipios.size());
            jdbcTemplate.update("""
                    UPDATE projects
                    SET municipality_id = (SELECT id FROM municipalities WHERE dane_code = ?)
                    WHERE id = ?
                    """, dane, proyecto);
        }
        long sinMunicipio = publicado("PRY-CALOR-SIN-MUN", "Sin municipio", autorId);
        jdbcTemplate.update("UPDATE projects SET municipality_id = NULL WHERE id = ?", sinMunicipio);

        mockMvc.perform(get("/api/v1/mapa/municipios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicion.calorDisponible").value(true))
                .andExpect(jsonPath("$.medicion.minimoTotalUbicable").value(20))
                .andExpect(jsonPath("$.medicion.minimoMunicipios").value(3))
                .andExpect(jsonPath("$.medicion.minimoPorMunicipioParaCalor").value(5))
                .andExpect(jsonPath("$.medicion.tramos[0].hasta").isNumber())
                .andExpect(jsonPath("$.medicion.tramos[1].desde").isNumber())
                .andExpect(jsonPath("$.medicion.tramos[1].desde").value(5))
                .andExpect(jsonPath("$.medicion.tramos[2].desde").value(10))
                .andExpect(jsonPath("$.medicion.tramos[3].desde").value(25))
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(21))
                .andExpect(jsonPath("$.cobertura.ubicables").value(20))
                .andExpect(jsonPath("$.cobertura.sinMunicipio").value(1))
                .andExpect(jsonPath("$.cobertura.municipiosConDatos").value(3));
    }

    @Test
    void losFiltrosSonComunesYTodosLosListadosRespetanSuTope() throws Exception {
        long grupoId = datos.crearGrupoAcademico(true);
        long visible = publicado("PRY-FILTRO-0001", "Filtrable", autorId);
        jdbcTemplate.update("UPDATE projects SET group_id = ?, year = 2025 WHERE id = ?", grupoId, visible);
        Long categoriaId = jdbcTemplate.queryForObject(
                "SELECT category_id FROM projects WHERE id = ?", Long.class, visible);

        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("categoriaId", String.valueOf(categoriaId))
                        .param("estado", "publicado")
                        .param("grupoId", String.valueOf(grupoId))
                        .param("ano", "2025"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").isString())
                .andExpect(jsonPath("$.content[0].categoria.id").isString())
                .andExpect(jsonPath("$.content[0].municipio.id").isString())
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-FILTRO-0001"));

        mockMvc.perform(get("/api/v1/mapa/proyectos").param("ano", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get("/api/v1/mapa/municipios").param("size", "9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(250));
        mockMvc.perform(get("/api/v1/mapa/proyectos").param("size", "9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(500));
        mockMvc.perform(get("/api/v1/mapa/filtros")
                        .param("tipo", "categoria").param("size", "9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
        mockMvc.perform(get("/api/v1/ods/indicadores").param("size", "9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(250));
    }

    @Test
    void laCoberturaDistingueTresEstadosYLasCincoAgrupacionesSoloSumanValidado() throws Exception {
        long grupoId = datos.crearGrupoAcademico(true);
        long sinDeclaracion = publicado("PRY-ODS-0001", "Sin declaración", autorId);
        long sinValidar = publicado("PRY-ODS-0002", "Declarado", autorId);
        long validado = publicado("PRY-ODS-0003", "Validado", autorId);
        for (long proyecto : List.of(sinDeclaracion, sinValidar, validado)) {
            jdbcTemplate.update("UPDATE projects SET group_id = ?, year = 2026 WHERE id = ?", grupoId, proyecto);
        }
        declararOds(sinValidar, 6);
        long declaracionValidada = declararOds(validado, 6);
        validarDeclaracion(validado, declaracionValidada);

        for (String dimension : List.of(
                "municipio", "departamento", "categoria", "universidad", "ano")) {
            mockMvc.perform(get("/api/v1/ods/indicadores").param("agruparPor", dimension))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(3))
                    .andExpect(jsonPath("$.cobertura.sinDeclaracion").value(1))
                    .andExpect(jsonPath("$.cobertura.declaradoSinValidar").value(1))
                    .andExpect(jsonPath("$.cobertura.validado").value(1))
                    .andExpect(jsonPath("$.content.length()").value(1))
                    .andExpect(jsonPath("$.content[0].grupo.tipo").value(dimension))
                    .andExpect(jsonPath("$.content[0].proyectosUnicos").value(1))
                    .andExpect(jsonPath("$.content[0].ods[0].numero").value(6))
                    .andExpect(jsonPath("$.content[0].ods[0].proyectos").value(1));
        }

        mockMvc.perform(get("/api/v1/ods/indicadores").param("numeroOds", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].proyectosUnicos").value(1))
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(3));

        mockMvc.perform(get("/api/v1/ods/indicadores").param("numeroOds", "14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(0))
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(3));

        mockMvc.perform(get("/api/v1/ods/indicadores").param("numeroOds", "18"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unaRevisionAutomaticaNoConvierteLaDeclaracionEnValidada() throws Exception {
        long proyecto = publicado("PRY-ODS-AUTO", "Revisión automática", autorId);
        long declaracion = declararOds(proyecto, 9);
        Long analisis = jdbcTemplate.queryForObject("""
                INSERT INTO project_analyses (project_id, status)
                VALUES (?, 'completado') RETURNING id
                """, Long.class, proyecto);
        Long revision = jdbcTemplate.queryForObject("""
                INSERT INTO project_reviews
                    (project_id, reviewer_id, decision, automated, analysis_id)
                VALUES (?, ?, 'aprobado', TRUE, ?) RETURNING id
                """, Long.class, proyecto, adminId, analisis);
        Long evento = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_validation_events
                    (declaration_id, project_id, project_review_id)
                VALUES (?, ?, ?) RETURNING id
                """, Long.class, declaracion, proyecto, revision);
        jdbcTemplate.update("""
                INSERT INTO project_sdg_validation_results
                    (validation_event_id, contribution_id, declaration_id, result)
                SELECT ?, contribucion.id, ?, 'validada'
                FROM project_sdg_contributions contribucion
                WHERE contribucion.declaration_id = ?
                """, evento, declaracion, declaracion);

        mockMvc.perform(get("/api/v1/ods/indicadores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(1))
                .andExpect(jsonPath("$.cobertura.declaradoSinValidar").value(1))
                .andExpect(jsonPath("$.cobertura.validado").value(0))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void configuracionYRutasAcordadasSonPublicasSinAbrirElPrefijoCompleto() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/configuracion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.styleUrl").value("https://tiles.openfreemap.org/styles/liberty"))
                .andExpect(jsonPath("$.demUrl").doesNotExist())
                .andExpect(jsonPath("$.terrainSourceId").doesNotExist());

        mockMvc.perform(get("/api/v1/mapa/filtros").param("tipo", "estado"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/ods/indicadores"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/mapa/ruta-futura"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/mapa/configuracion"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Entrar en un departamento recorta en el servidor.
     *
     * <p>El mapa abre liso y pide los proyectos de un solo departamento cuando
     * el usuario entra en él. Ese recorte <strong>no puede hacerse en el
     * navegador</strong>: filtrar sobre una descarga general dejaría fuera, en
     * silencio, todo lo que no cupiera en la primera página, el recuento del
     * departamento saldría corto y nadie podría notarlo.
     *
     * <p>Llegó sin ninguna prueba. Es un filtro que se concatena al SQL, que es
     * exactamente la clase de código que ya se coló roto una vez.
     */
    @Test
    void entrarEnUnDepartamentoDejaFueraLosDeLosDemas() throws Exception {
        long enMagdalena = publicado("PRY-DPTO-0001", "En Magdalena", autorId);
        long enAtlantico = publicado("PRY-DPTO-0002", "En Atlántico", autorId);
        moverAMunicipio(enAtlantico, "08001");

        Long magdalena = departamentoDe(enMagdalena);
        Long atlantico = departamentoDe(enAtlantico);
        assertThat(magdalena).isNotEqualTo(atlantico);

        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(magdalena)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-DPTO-0001"));

        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(atlantico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-DPTO-0002"));

        // El total tiene que ser el del departamento, no el de la región: es lo
        // que decide si el cliente ofrece traer más y cuántos dice que faltan.
        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(magdalena)))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        // El mismo recorte tiene que atravesar todas las lecturas que pintan el
        // mapa; si una sola lo pierde, quedan gotas de otros departamentos.
        mockMvc.perform(get("/api/v1/mapa/departamentos")
                        .param("departamentoId", String.valueOf(magdalena)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(String.valueOf(magdalena)));
        mockMvc.perform(get("/api/v1/mapa/municipios")
                        .param("departamentoId", String.valueOf(magdalena)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].departamento.id")
                        .value(String.valueOf(magdalena)));
        mockMvc.perform(get("/api/v1/mapa/agregados")
                        .param("departamentoId", String.valueOf(magdalena)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].proyectos").value(1));
    }

    /**
     * El recorte por departamento no relaja la visibilidad. Es la trampa de
     * cualquier filtro nuevo que se suma al mismo fragmento SQL: basta que se
     * concatene en el sitio equivocado para que pase por delante del alcance y
     * un anónimo vea borradores ajenos con solo pedir un departamento.
     */
    @Test
    void elRecortePorDepartamentoNoDejaVerLoQueElAlcanceEsconde() throws Exception {
        datos.crearProyecto("PRY-DPTO-0003", "Borrador ajeno", otroId, "borrador");
        long visible = publicado("PRY-DPTO-0004", "Publicado", autorId);
        Long departamento = departamentoDe(visible);

        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(departamento)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-DPTO-0004"));
    }

    /** Un departamento sin proyectos visibles responde vacío, no falla. */
    @Test
    void unDepartamentoSinProyectosDevuelveLaListaVacia() throws Exception {
        publicado("PRY-DPTO-0005", "En Magdalena", autorId);
        Long sucre = jdbcTemplate.queryForObject(
                "SELECT id FROM departments WHERE dane_code = '70'", Long.class);

        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(sucre)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void laMultilocalizacionPintaCadaMunicipioSinDuplicarLaCoberturaDelProyecto() throws Exception {
        long proyecto = publicado("PRY-MULTI-0001", "Proyecto en dos territorios", autorId);
        Long barranquilla = municipioPorDane("08001");
        Long valledupar = municipioPorDane("20001");
        jdbcTemplate.update("""
                INSERT INTO project_locations (project_id, municipality_id, is_target_population)
                VALUES (?, ?, TRUE), (?, ?, TRUE)
                """, proyecto, barranquilla, proyecto, valledupar);

        mockMvc.perform(get("/api/v1/mapa/municipios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(1))
                .andExpect(jsonPath("$.cobertura.ubicables").value(1))
                .andExpect(jsonPath("$.cobertura.municipiosConDatos").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].proyectos").value(1))
                .andExpect(jsonPath("$.content[1].proyectos").value(1));

        mockMvc.perform(get("/api/v1/mapa/proyectos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-MULTI-0001"));

        Long atlantico = departamentoPorMunicipio(barranquilla);
        Long cesar = departamentoPorMunicipio(valledupar);
        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(atlantico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].municipio.id")
                        .value(String.valueOf(barranquilla)));
        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(cesar)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].municipio.id")
                        .value(String.valueOf(valledupar)));

        long declaracion = declararOds(proyecto, 11);
        validarDeclaracion(proyecto, declaracion);
        mockMvc.perform(get("/api/v1/ods/indicadores").param("agruparPor", "municipio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.proyectosVisibles").value(1))
                .andExpect(jsonPath("$.cobertura.validado").value(1))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].proyectosUnicos").value(1))
                .andExpect(jsonPath("$.content[1].proyectosUnicos").value(1));
    }

    /**
     * Es lo que permite que dos proyectos del mismo municipio dejen de ser una
     * sola gota: cuando la ubicación trae su punto, manda ese; cuando no, sigue
     * mandando el centroide del municipio y no se inventa ninguno.
     */
    @Test
    void elPuntoDeclaradoDeLaUbicacionGanaAlCentroideDelMunicipio() throws Exception {
        long situado = publicado("PRY-PUNTO-0001", "Proyecto con punto propio", autorId);
        long sinSituar = publicado("PRY-PUNTO-0002", "Proyecto sin punto", autorId);
        Long barranquilla = municipioPorDane("08001");
        jdbcTemplate.update("""
                INSERT INTO project_locations
                    (project_id, municipality_id, is_target_population, latitude, longitude)
                VALUES (?, ?, TRUE, 10.963889, -74.796387)
                """, situado, barranquilla);
        jdbcTemplate.update("""
                INSERT INTO project_locations (project_id, municipality_id, is_target_population)
                VALUES (?, ?, TRUE)
                """, sinSituar, barranquilla);

        Long atlantico = departamentoPorMunicipio(barranquilla);
        var respuesta = mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(atlantico)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andReturn().getResponse().getContentAsString();

        var centroide = jdbcTemplate.queryForMap(
                "SELECT latitude, longitude FROM municipalities WHERE id = ?", barranquilla);
        var conPunto = com.jayway.jsonpath.JsonPath.<java.util.List<Object>>read(
                respuesta, "$.content[?(@.codigo == 'PRY-PUNTO-0001')].municipio.latitud");
        var sinPunto = com.jayway.jsonpath.JsonPath.<java.util.List<Object>>read(
                respuesta, "$.content[?(@.codigo == 'PRY-PUNTO-0002')].municipio.latitud");

        assertThat(new java.math.BigDecimal(conPunto.get(0).toString()))
                .isEqualByComparingTo("10.963889");
        assertThat(new java.math.BigDecimal(sinPunto.get(0).toString()))
                .isEqualByComparingTo((java.math.BigDecimal) centroide.get("latitude"));
    }

    /**
     * La invariante del mapa: <strong>lo que suman las chinchetas no cambia al
     * hacer zoom</strong>.
     *
     * <p>Antes cada nivel contaba proyectos distintos dentro de su propia
     * agrupación, así que un proyecto aplicado en cuatro municipios contaba una
     * vez en el departamento y cuatro al bajar a municipios: el mismo mapa daba
     * 1 alejado y 4 acercado, y parecía que se inventaba proyectos. Ahora los
     * tres niveles cuentan presencias —pares proyecto-municipio— y cada par cae
     * en exactamente un municipio, un hexágono y un departamento.
     *
     * <p>Se comprueba con un proyecto en cuatro municipios del mismo
     * departamento, que es el caso que lo destapó: si el departamento volviera a
     * contar proyectos distintos diría 1 y la prueba caería.
     */
    @Test
    void lasTresEscalasSumanLoMismoAunqueUnProyectoEsteEnVariosMunicipios() throws Exception {
        long proyecto = publicado("PRY-PRESENCIA-1", "Proyecto en cuatro municipios", autorId);
        String[] municipiosDelCesar = { "20001", "20011", "20013", "20032" };
        for (String dane : municipiosDelCesar) {
            jdbcTemplate.update("""
                    INSERT INTO project_locations (project_id, municipality_id, is_target_population)
                    VALUES (?, ?, TRUE)
                    """, proyecto, municipioPorDane(dane));
        }
        // No hace falta vaciar `projects.municipality_id`: la rama de
        // compatibilidad de la vista solo entra cuando el proyecto **no** tiene
        // ninguna fila en `project_locations`, y este tiene cuatro.
        long porMunicipio = sumaDe("/api/v1/mapa/municipios", "$.content[*].proyectos");
        long porDepartamento = sumaDe("/api/v1/mapa/departamentos", "$.content[*].proyectos");
        // `/agregados` y no `/calor`: el mapa de calor se niega a pintar por
        // debajo de su volumen mínimo, y las gotas de la banda intermedia salen
        // de aquí.
        long porHexagono = sumaDe("/api/v1/mapa/agregados", "$.content[*].proyectos");

        assertThat(porMunicipio).isEqualTo(municipiosDelCesar.length);
        assertThat(porDepartamento).isEqualTo(porMunicipio);
        assertThat(porHexagono).isEqualTo(porMunicipio);

        // Y la cabecera distingue las dos preguntas: un proyecto, cuatro sitios.
        mockMvc.perform(get("/api/v1/mapa/municipios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cobertura.ubicables").value(1))
                .andExpect(jsonPath("$.cobertura.ubicaciones").value(municipiosDelCesar.length));
    }

    /**
     * Una lista vacía aquí sería un cero silencioso, y un cero se parece
     * demasiado a un recuento legítimo: la respuesta entra en el mensaje del
     * fallo para que se vea qué devolvió de verdad.
     */
    private long sumaDe(String ruta, String expresion) throws Exception {
        String cuerpo = mockMvc.perform(get(ruta).param("size", "250"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        java.util.List<Object> valores =
                com.jayway.jsonpath.JsonPath.read(cuerpo, expresion);
        assertThat(valores).as("%s no devolvió nada en %s: %s", ruta, expresion, cuerpo)
                .isNotEmpty();
        return valores.stream().mapToLong(v -> Long.parseLong(v.toString())).sum();
    }

    private void moverAMunicipio(long proyectoId, String codigoDaneMunicipio) {
        jdbcTemplate.update("""
                UPDATE projects SET municipality_id =
                    (SELECT id FROM municipalities WHERE dane_code = ?)
                WHERE id = ?
                """, codigoDaneMunicipio, proyectoId);
    }

    private Long departamentoDe(long proyectoId) {
        return jdbcTemplate.queryForObject("""
                SELECT municipio.department_id
                FROM projects proyecto
                JOIN municipalities municipio ON municipio.id = proyecto.municipality_id
                WHERE proyecto.id = ?
                """, Long.class, proyectoId);
    }

    private Long municipioPorDane(String codigoDane) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = ?", Long.class, codigoDane);
    }

    private Long departamentoPorMunicipio(long municipioId) {
        return jdbcTemplate.queryForObject(
                "SELECT department_id FROM municipalities WHERE id = ?", Long.class, municipioId);
    }

    /**
     * La lista que abre una ficha de ODS del mapa.
     *
     * <p>Comprueba las tres cosas que pueden hacer que los dos números de la
     * misma pantalla se contradigan: que recorte de verdad, que use la misma
     * vara que los indicadores —contribución <strong>validada</strong>, no
     * declarada— y que el total de la página se recorte también. Si el total
     * ignorara el filtro, «Cargar más» prometería proyectos que no existen.
     */
    @Test
    void laListaPorOdsUsaLaContribucionValidadaYRecortaTambienElTotal() throws Exception {
        long educacion = publicado("PRY-MAPA-ODS-04", "Aula digital", autorId);
        long declaracionEducacion = declararOds(educacion, 4);
        validarDeclaracion(educacion, declaracionEducacion);

        long ciudades = publicado("PRY-MAPA-ODS-11", "Andenes accesibles", autorId);
        long declaracionCiudades = declararOds(ciudades, 11);
        validarDeclaracion(ciudades, declaracionCiudades);

        // Declarado y sin validar: la ficha del departamento no lo cuenta, así
        // que esta lista tampoco puede enseñarlo.
        long sinValidar = publicado("PRY-MAPA-ODS-SIN", "Declarado sin revisar", autorId);
        declararOds(sinValidar, 4);

        mockMvc.perform(get("/api/v1/mapa/proyectos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(3));

        mockMvc.perform(get("/api/v1/mapa/proyectos").param("numeroOds", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-MAPA-ODS-04"))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        mockMvc.perform(get("/api/v1/mapa/proyectos").param("numeroOds", "11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-MAPA-ODS-11"));

        // Un objetivo sin nadie devuelve la lista vacía, no la lista entera.
        mockMvc.perform(get("/api/v1/mapa/proyectos").param("numeroOds", "17"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    /**
     * Un proyecto que se aplica en cuatro municipios del MISMO departamento sale
     * una vez, no cuatro.
     *
     * <p>Es el fallo que más se parece a un dato inventado: la ficha del
     * departamento cuenta proyectos distintos y diría «1», mientras la lista
     * —que expande el proyecto por cada ubicación— enseñaría cuatro filas
     * iguales. Los dos números de la misma pantalla se contradirían, y el que
     * parecería roto es el pequeño.
     */
    @Test
    void unProyectoConVariasUbicacionesEnElMismoDepartamentoSaleUnaSolaVez() throws Exception {
        long proyecto = publicado("PRY-MAPA-ODS-MULTI", "En media Guajira", autorId);
        long declaracion = declararOds(proyecto, 6);
        validarDeclaracion(proyecto, declaracion);

        Long riohacha = municipioPorDane("44001");
        Long maicao = municipioPorDane("44430");
        Long uribia = municipioPorDane("44847");
        jdbcTemplate.update("""
                INSERT INTO project_locations (project_id, municipality_id, is_target_population)
                VALUES (?, ?, TRUE), (?, ?, TRUE), (?, ?, TRUE)
                """, proyecto, riohacha, proyecto, maicao, proyecto, uribia);

        Long guajira = departamentoPorMunicipio(riohacha);
        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(guajira))
                        .param("numeroOds", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-MAPA-ODS-MULTI"));
    }

    /**
     * Y si las ubicaciones caen en DEPARTAMENTOS distintos, sale en los dos.
     *
     * <p>Porque en los dos se hace. No es una duplicación: la ficha de cada
     * departamento cuenta lo que ocurre en su territorio, y esconderlo en uno de
     * ellos daría por buena una lectura territorial incompleta. Los datos de
     * demostración no tienen hoy ningún proyecto así, de modo que sin esta
     * prueba el caso quedaría solo razonado.
     */
    @Test
    void unProyectoRepartidoEntreDosDepartamentosSaleEnLosDos() throws Exception {
        long proyecto = publicado("PRY-MAPA-ODS-DOSDEP", "Corredor entre dos", autorId);
        long declaracion = declararOds(proyecto, 13);
        validarDeclaracion(proyecto, declaracion);

        Long santaMarta = municipioPorDane("47001");
        Long riohacha = municipioPorDane("44001");
        jdbcTemplate.update("""
                INSERT INTO project_locations (project_id, municipality_id, is_target_population)
                VALUES (?, ?, TRUE), (?, ?, TRUE)
                """, proyecto, santaMarta, proyecto, riohacha);

        for (Long municipio : List.of(santaMarta, riohacha)) {
            mockMvc.perform(get("/api/v1/mapa/proyectos")
                            .param("departamentoId",
                                    String.valueOf(departamentoPorMunicipio(municipio)))
                            .param("numeroOds", "13"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1))
                    .andExpect(jsonPath("$.content[0].codigo").value("PRY-MAPA-ODS-DOSDEP"));
        }

        // Y en un tercero donde no está, no sale.
        Long atlantico = departamentoPorMunicipio(municipioPorDane("08001"));
        mockMvc.perform(get("/api/v1/mapa/proyectos")
                        .param("departamentoId", String.valueOf(atlantico))
                        .param("numeroOds", "13"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    /**
     * Un objetivo que no existe no se ignora en silencio: ignorarlo devolvería
     * la lista entera como si el recorte se hubiera aplicado, y quien abrió
     * «los 3 proyectos del ODS 4» vería trece sin enterarse de nada.
     */
    @Test
    void unObjetivoFueraDelCatalogoEsPeticionMalFormada() throws Exception {
        publicado("PRY-MAPA-ODS-400", "Cualquiera", autorId);

        mockMvc.perform(get("/api/v1/mapa/proyectos").param("numeroOds", "42"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/mapa/proyectos").param("numeroOds", "0"))
                .andExpect(status().isBadRequest());
    }

    private long publicado(String codigo, String titulo, long propietario) {
        long proyecto = datos.crearProyecto(codigo, titulo, propietario, "publicado");
        datos.otorgarConsentimiento(proyecto, propietario);
        return proyecto;
    }

    private long declararOds(long proyectoId, int numero) {
        Long declaracion = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_declarations (project_id, version, declared_by)
                VALUES (?, 1, ?) RETURNING id
                """, Long.class, proyectoId, autorId);
        jdbcTemplate.update("""
                INSERT INTO project_sdg_contributions
                    (declaration_id, sdg_number, contribution, primary_contribution, automated)
                VALUES (?, ?, 'Contribución verificable en el territorio.', TRUE, FALSE)
                """, declaracion, numero);
        return declaracion;
    }

    private void validarDeclaracion(long proyectoId, long declaracionId) {
        Long revision = jdbcTemplate.queryForObject("""
                INSERT INTO project_reviews (project_id, reviewer_id, decision)
                VALUES (?, ?, 'aprobado') RETURNING id
                """, Long.class, proyectoId, adminId);
        Long evento = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_validation_events
                    (declaration_id, project_id, project_review_id)
                VALUES (?, ?, ?) RETURNING id
                """, Long.class, declaracionId, proyectoId, revision);
        jdbcTemplate.update("""
                INSERT INTO project_sdg_validation_results
                    (validation_event_id, contribution_id, declaration_id, result)
                SELECT ?, contribucion.id, ?, 'validada'
                FROM project_sdg_contributions contribucion
                WHERE contribucion.declaration_id = ?
                """, evento, declaracionId, declaracionId);
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode sesion = objectMapper.readTree(cuerpo);
        return sesion.get("accessToken").asText();
    }
}
