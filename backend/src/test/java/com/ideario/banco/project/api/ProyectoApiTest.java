package com.ideario.banco.project.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.project.domain.ProjectEntity;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class ProyectoApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProyectoService proyectoService;

    private long autorId;
    private long adminId;
    private long otroAutorId;
    private long grupoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        otroAutorId = datos.crearUsuario(
                OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
    }

    // ----- Alta -------------------------------------------------------------

    @Test
    void elAltaDevuelveUnCodigoConElFormatoAcordado() throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.estado").value("borrador"))
                .andReturn().getResponse().getContentAsString();

        assertThat(objectMapper.readTree(cuerpo).get("codigo").asText())
                .matches("PRY-\\d{4}-\\d{4,}");
        assertThat(objectMapper.readTree(cuerpo).get("grupoId").asText())
                .isEqualTo(String.valueOf(grupoId));
    }

    @Test
    void elAltaEscribeLaFilaInicialDelHistorial() throws Exception {
        long proyectoId = crearBorrador();

        Integer filas = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_status_history
                WHERE project_id = ? AND previous_status IS NULL AND new_status = 'borrador'
                  AND changed_by = ?
                """, Integer.class, proyectoId, autorId);
        assertThat(filas).isOne();
    }

    @Test
    void unGrupoInexistenteSeRechaza() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"999999\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unGrupoDesactivadoSeRechaza() throws Exception {
        jdbcTemplate.update("UPDATE academic_groups SET active = FALSE WHERE id = ?", grupoId);

        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("desactivado")));
    }

    @Test
    void elGrupoEsObligatorio() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Dos altas a la vez no pueden compartir código: `projects.code` es único y
     * la colisión reventaría en producción, no aquí.
     */
    @Test
    void creacionesConcurrentesNoRepitenElCodigo() throws Exception {
        int concurrentes = 8;
        List<Callable<String>> altas = new ArrayList<>();
        for (int i = 0; i < concurrentes; i++) {
            altas.add(() -> proyectoService.crearBorrador(autorId, grupoId).getCode());
        }

        ExecutorService hilos = Executors.newFixedThreadPool(concurrentes);
        Set<String> codigos;
        try {
            List<Future<String>> resultados = hilos.invokeAll(altas);
            codigos = new java.util.HashSet<>();
            for (Future<String> resultado : resultados) {
                codigos.add(resultado.get());
            }
        } finally {
            hilos.shutdown();
        }

        assertThat(codigos).hasSize(concurrentes);
        Integer enBase = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT code) FROM projects", Integer.class);
        assertThat(enBase).isEqualTo(concurrentes);
    }

    // ----- Propiedad (RN-003) -----------------------------------------------

    @Test
    void unAutorNoLeeElProyectoDeOtro() throws Exception {
        long ajeno = crearBorrador();

        mockMvc.perform(get("/api/v1/proyectos/" + ajeno)
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAutorNoEditaElProyectoDeOtro() throws Exception {
        long ajeno = crearBorrador();

        mockMvc.perform(put("/api/v1/proyectos/" + ajeno)
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Secuestrado\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAutorNoEnviaElProyectoDeOtro() throws Exception {
        long ajeno = crearBorrador();

        mockMvc.perform(post("/api/v1/proyectos/" + ajeno + "/envio")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    /** Un proyecto inexistente y uno ajeno responden igual: no se puede enumerar. */
    @Test
    void unProyectoInexistenteRespondeIgualQueUnoAjeno() throws Exception {
        long ajeno = crearBorrador();

        int ajenoEstado = mockMvc.perform(get("/api/v1/proyectos/" + ajeno)
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andReturn().getResponse().getStatus();
        int inexistenteEstado = mockMvc.perform(get("/api/v1/proyectos/999999")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andReturn().getResponse().getStatus();

        assertThat(ajenoEstado).isEqualTo(inexistenteEstado).isEqualTo(404);
    }

    @Test
    void elAdministradorSiVeCualquierProyecto() throws Exception {
        long proyectoId = crearBorrador();

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(String.valueOf(proyectoId)));
    }

    @Test
    void sinTokenNoSeAccede() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/mios")).andExpect(status().isUnauthorized());
    }

    // ----- Edición (RN-004) -------------------------------------------------

    @Test
    void unBorradorPuedeCorregirSuGrupoAcademico() throws Exception {
        long proyectoId = crearBorrador();
        long grupoNuevo = crearGrupoHermano(true);

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoNuevo + "\","
                                + "\"actualizadoEl\":\"" + versionDe(proyectoId) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grupoId").value(String.valueOf(grupoNuevo)));

        assertThat(grupoDelProyecto(proyectoId)).isEqualTo(grupoNuevo);
    }

    @Test
    void unProyectoDevueltoPuedeCorregirSuGrupoAcademico() throws Exception {
        long proyectoId = crearBorrador();
        long grupoNuevo = crearGrupoHermano(true);
        enEstado(proyectoId, "devuelto");

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoNuevo + "\","
                                + "\"actualizadoEl\":\"" + versionDe(proyectoId) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("devuelto"))
                .andExpect(jsonPath("$.grupoId").value(String.valueOf(grupoNuevo)));

        assertThat(grupoDelProyecto(proyectoId)).isEqualTo(grupoNuevo);
    }

    @Test
    void alCorregirLaFichaSeRechazaUnGrupoInexistenteSinPerderElActual() throws Exception {
        long proyectoId = crearBorrador();

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"999999\","
                                + "\"actualizadoEl\":\"" + versionDe(proyectoId) + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("no existe")));

        assertThat(grupoDelProyecto(proyectoId)).isEqualTo(grupoId);
    }

    @Test
    void alCorregirLaFichaSeRechazaUnGrupoInactivoSinPerderElActual() throws Exception {
        long proyectoId = crearBorrador();
        long grupoInactivo = crearGrupoHermano(false);

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoInactivo + "\","
                                + "\"actualizadoEl\":\"" + versionDe(proyectoId) + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("desactivado")));

        assertThat(grupoDelProyecto(proyectoId)).isEqualTo(grupoId);
    }

    @Test
    void elGrupoNoCambiaCuandoElProyectoYaNoEsEditable() throws Exception {
        long proyectoId = crearBorrador();
        long grupoNuevo = crearGrupoHermano(true);
        enEstado(proyectoId, "enviado");

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoNuevo + "\"}"))
                .andExpect(status().isConflict());

        assertThat(grupoDelProyecto(proyectoId)).isEqualTo(grupoId);
    }

    @Test
    void cambiarElGrupoDeUnProyectoAjenoMantieneElIdorEn404() throws Exception {
        long proyectoAjeno = proyectoService.crearBorrador(otroAutorId, grupoId).getId();
        long grupoNuevo = crearGrupoHermano(true);

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoAjeno)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoNuevo + "\"}"))
                .andExpect(status().isNotFound());

        assertThat(grupoDelProyecto(proyectoAjeno)).isEqualTo(grupoId);
    }

    @Test
    void unaVersionObsoletaNoPisaLosCambiosDeOtraSesion() throws Exception {
        long proyectoId = crearBorrador();
        String token = acceso(AUTOR);
        String versionInicial = objectMapper.readTree(mockMvc.perform(
                        get("/api/v1/proyectos/" + proyectoId)
                                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actualizadoEl").isNotEmpty())
                .andReturn().getResponse().getContentAsString()).get("actualizadoEl").asText();

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.createObjectNode()
                                .put("titulo", "Cambio de la primera sesión")
                                .put("actualizadoEl", versionInicial).toString()))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.createObjectNode()
                                .put("titulo", "Cambio obsoleto")
                                .put("actualizadoEl", versionInicial).toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("otra sesión")));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT title FROM projects WHERE id = ?", String.class, proyectoId))
                .isEqualTo("Cambio de la primera sesión");
    }

    /**
     * Reproduce, sin depender del reloj, el conflicto que apareció guardando el
     * formulario a mano: `@LastModifiedDate` deja en memoria un `Instant` con
     * precisión de nanosegundo, esa es la cifra que viaja tal cual en la
     * respuesta del guardado, y `updated_at` es `TIMESTAMPTZ` —Postgres solo
     * conserva microsegundos—. La siguiente vez que el cliente manda esa misma
     * marca, comparaba contra la fila releída de la base, ya truncada, y el
     * guardado se rechazaba contra sí mismo. Aquí se fabrica esa diferencia a
     * propósito —de forma determinista, en vez de esperar a que el reloj de la
     * máquina la produzca por casualidad— sumando unos nanosegundos a una
     * versión real y comprobando que el guardado la sigue aceptando.
     */
    @Test
    void unaMarcaConRuidoPorDebajoDelMicrosegundoNoBloqueaElGuardado() throws Exception {
        long proyectoId = crearBorrador();
        String token = acceso(AUTOR);
        Instant versionReal = Instant.parse(versionDe(proyectoId));
        String versionConRuido = versionReal.plusNanos(321).toString();

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.createObjectNode()
                                .put("titulo", "Guardado con ruido de nanosegundo")
                                .put("actualizadoEl", versionConRuido).toString()))
                .andExpect(status().isOk());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT title FROM projects WHERE id = ?", String.class, proyectoId))
                .isEqualTo("Guardado con ruido de nanosegundo");
    }

    /**
     * El caso que la primera corrección —truncar en vez de redondear— seguía
     * fallando, y que un primer intento de esta prueba también fabricaba mal:
     * inventar un valor con exactamente «.5» de más no reproduce el error real,
     * reproduce OTRA cosa —una versión distinta a la guardada de verdad, que
     * con razón se rechaza—.
     *
     * <p>El caso real es otro: la RESPUESTA de un guardado lleva el
     * {@code Instant.now()} tal cual quedó en memoria, con precisión de
     * nanosegundo; lo que Postgres realmente escribió en la fila puede ser un
     * microsegundo distinto si ese sobrante redondeaba hacia arriba. Por eso
     * aquí no se inventa nada: se hacen dos guardados seguidos usando, para el
     * segundo, la marca que el PRIMERO devolvió tal cual —lo mismo que hace un
     * cliente real—. Si el redondeo no reprodujera el de Postgres, el segundo
     * guardado fallaría justo en los guardados donde el sobrante cae en la
     * mitad de arriba, sin patrón visible desde fuera: se vio así al probar el
     * formulario a mano, fallando una vez sí y la siguiente no.
     */
    @Test
    void laMarcaQueDevuelveUnGuardadoSirvePARAElSiguiente() throws Exception {
        long proyectoId = crearBorrador();
        String token = acceso(AUTOR);
        String version = versionDe(proyectoId);

        for (int intento = 1; intento <= 20; intento++) {
            String cuerpo = mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.createObjectNode()
                                    .put("titulo", "Guardado encadenado " + intento)
                                    .put("actualizadoEl", version).toString()))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            version = objectMapper.readTree(cuerpo).get("actualizadoEl").asText();
        }

        assertThat(jdbcTemplate.queryForObject(
                "SELECT title FROM projects WHERE id = ?", String.class, proyectoId))
                .isEqualTo("Guardado encadenado 20");
    }

    /**
     * El agujero que dejaba la comprobación anterior: no mandar la versión la
     * saltaba entera. El cliente de Angular siempre la manda, así que en
     * pantalla no se notaba; cualquier otro consumidor pisaba en silencio.
     */
    @Test
    void guardarSinDeclararLaVersionLeidaSeRechaza() throws Exception {
        long proyectoId = crearBorrador();

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Sin declarar la versión\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("otra sesión")));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT title FROM projects WHERE id = ?", String.class, proyectoId))
                .isNull();
    }

    @Test
    void unGrupoActivoNoSeAceptaSiSuProcedenciaEstaInactiva() throws Exception {
        long proyectoId = crearBorrador();
        long grupoNuevo = crearGrupoHermano(true);
        Long asignaturaId = jdbcTemplate.queryForObject(
                "SELECT subject_id FROM academic_groups WHERE id = ?", Long.class, grupoNuevo);
        Long facultadId = jdbcTemplate.queryForObject(
                "SELECT faculty_id FROM subjects WHERE id = ?", Long.class, asignaturaId);
        Long universidadId = jdbcTemplate.queryForObject(
                "SELECT university_id FROM faculties WHERE id = ?", Long.class, facultadId);

        rechazarGrupoConNivelInactivo(
                proyectoId, grupoNuevo, "subjects", asignaturaId);
        rechazarGrupoConNivelInactivo(
                proyectoId, grupoNuevo, "faculties", facultadId);
        rechazarGrupoConNivelInactivo(
                proyectoId, grupoNuevo, "universities", universidadId);

        assertThat(grupoDelProyecto(proyectoId)).isEqualTo(grupoId);
    }

    @Test
    void unProyectoEnviadoNoSeEdita() throws Exception {
        long proyectoId = crearBorrador();
        completarFicha(proyectoId);
        adjuntarDocumento(proyectoId);
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"Tarde\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void elEstadoNoSePuedeFijarDesdeElCuerpo() throws Exception {
        long proyectoId = crearBorrador();

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Intento","estado":"publicado","codigo":"PRY-1999-0001",
                                 "actualizadoEl":"%s"}""".formatted(versionDe(proyectoId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("borrador"))
                .andExpect(jsonPath("$.codigo").value(
                        org.hamcrest.Matchers.startsWith("PRY-")));

        String codigo = jdbcTemplate.queryForObject(
                "SELECT code FROM projects WHERE id = ?", String.class, proyectoId);
        assertThat(codigo).isNotEqualTo("PRY-1999-0001");
    }

    @Test
    void lasMutacionesDeAutorRevalidanSuspensionRolYNivelSuperiorEnBase() throws Exception {
        long proyectoPropio = crearBorrador();
        long proyectoAjeno = proyectoService.crearBorrador(otroAutorId, grupoId).getId();
        String tokenEmitidoComoEstudiante = acceso(AUTOR);

        jdbcTemplate.update("UPDATE users SET suspension = 'envio' WHERE id = ?", autorId);
        actualizarTitulo(proyectoPropio, tokenEmitidoComoEstudiante, "Puede corregir", 200);
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + tokenEmitidoComoEstudiante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoPropio + "/envio")
                        .header("Authorization", "Bearer " + tokenEmitidoComoEstudiante))
                .andExpect(status().isForbidden());

        jdbcTemplate.update("UPDATE users SET suspension = 'total' WHERE id = ?", autorId);
        actualizarTitulo(proyectoPropio, tokenEmitidoComoEstudiante, "Tampoco cambia", 403);
        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .header("Authorization", "Bearer " + tokenEmitidoComoEstudiante))
                .andExpect(status().isUnauthorized());

        jdbcTemplate.update("UPDATE users SET suspension = 'ninguna' WHERE id = ?", autorId);
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", autorId);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = 'ADMINISTRADOR'
                """, autorId);

        actualizarTitulo(proyectoAjeno, tokenEmitidoComoEstudiante, "Ajeno", 404);
        actualizarTitulo(proyectoPropio, tokenEmitidoComoEstudiante, "Admin corriente", 403);

        jdbcTemplate.update("""
                UPDATE users
                SET superadmin = TRUE,
                    superadmin_granted_by = id,
                    superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, autorId);
        actualizarTitulo(proyectoPropio, tokenEmitidoComoEstudiante, "Nivel superior", 200);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT title FROM projects WHERE id = ?", String.class, proyectoPropio))
                .isEqualTo("Nivel superior");
    }

    // ----- Envío ------------------------------------------------------------

    @Test
    void enviarConLaFichaVaciaDevuelveTodosLosCamposQueFaltan() throws Exception {
        long proyectoId = crearBorrador();

        String cuerpo = mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity())
                .andReturn().getResponse().getContentAsString();

        JsonNode errores = objectMapper.readTree(cuerpo).get("errors");
        List<String> campos = new ArrayList<>();
        errores.forEach(error -> campos.add(error.get("field").asText()));

        assertThat(campos).contains(
                "titulo", "tipo", "categoria", "resumen", "planteamientoProblema",
                "objetivoGeneral", "objetivosEspecificos", "metodologia", "palabrasClave",
                "documentoPrincipal", "autorizaPublicacion")
                .doesNotContain("ods");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId))
                .isEqualTo("borrador");
    }

    /** Falta solo el documento: la lista tiene que traer ese y nada más. */
    @Test
    void enviarSinDocumentoSenalaSoloEseCampo() throws Exception {
        long proyectoId = crearBorrador();
        completarFicha(proyectoId);

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors[0].field").value("documentoPrincipal"));
    }

    @Test
    void elEnvioCompletoCambiaElEstadoYEscribeElHistorial() throws Exception {
        long proyectoId = crearBorrador();
        completarFicha(proyectoId);
        adjuntarDocumento(proyectoId);

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("enviado"))
                .andExpect(jsonPath("$.recibidoEl").isNotEmpty());

        Integer transicion = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_status_history
                WHERE project_id = ? AND previous_status = 'borrador' AND new_status = 'enviado'
                  AND changed_by = ? AND created_at IS NOT NULL
                """, Integer.class, proyectoId, autorId);
        assertThat(transicion).isOne();
    }

    /** `recibidoEl` es el primer envío: un reenvío posterior no lo mueve. */
    @Test
    void elReenvioNoCambiaLaFechaDePrimerEnvio() throws Exception {
        long proyectoId = crearBorrador();
        completarFicha(proyectoId);
        adjuntarDocumento(proyectoId);
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/envio")
                .header("Authorization", "Bearer " + acceso(AUTOR)));

        Instant primerEnvio = jdbcTemplate.queryForObject("""
                SELECT MIN(created_at) FROM project_status_history
                WHERE project_id = ? AND new_status = 'enviado'
                """, Timestamp.class, proyectoId).toInstant();

        // El administrador devuelve y el autor reenvía.
        jdbcTemplate.update("UPDATE projects SET status = 'devuelto' WHERE id = ?", proyectoId);
        jdbcTemplate.update("""
                INSERT INTO project_status_history (project_id, changed_by, previous_status,
                                                    new_status, created_at, updated_at)
                VALUES (?, ?, 'enviado', 'devuelto', ?, ?)
                """, proyectoId, autorId, Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recibidoEl").value(
                        org.hamcrest.Matchers.startsWith(primerEnvio.toString().substring(0, 19))));
    }

    // ----- Listados ---------------------------------------------------------

    @Test
    void elListadoPropioSoloTraeLosPropios() throws Exception {
        crearBorrador();
        crearBorrador();
        proyectoService.crearBorrador(otroAutorId, grupoId);

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("bandeja", "borradores")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    void elTamanoDePaginaSeAcotaACien() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/mios?size=500")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
    }

    @Test
    void elListadoCompletoEsSoloDelAdministrador() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void elAdministradorFiltraPorEstado() throws Exception {
        crearBorrador();

        mockMvc.perform(get("/api/v1/proyectos?estado=borrador")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/v1/proyectos?estado=publicado")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    /**
     * El catálogo de gestión enseña lo ya validado, y eso son dos estados a la
     * vez. Por eso `estado` se puede repetir: pedir uno y descartar el otro en el
     * cliente rompería el recuento y la paginación, que se calculan aquí.
     */
    @Test
    void elAdministradorFiltraPorVariosEstadosALaVez() throws Exception {
        enEstado(crearBorrador(), "aprobado");
        enEstado(crearBorrador(), "publicado");
        crearBorrador();

        catalogoFiltradoPor("estado=aprobado&estado=publicado", 2);
        catalogoFiltradoPor("estado=aprobado", 1);
        catalogoFiltradoPor("estado=borrador", 1);
        // Sin el parámetro no hay recorte de estado: salen los tres.
        catalogoFiltradoPor("size=20", 3);
    }

    /**
     * La tarjeta del catálogo enseña nombres, no identificadores, así que la
     * respuesta trae la categoría, la ubicación y el año ya resueltos. Se
     * comprueba con el municipio porque es el cruce más largo: proyecto →
     * municipio → departamento.
     */
    @Test
    void elCatalogoTraeLaFichaQuePintaLaTarjeta() throws Exception {
        long proyecto = crearBorrador();
        ubicarEn(proyecto, "08001");
        jdbcTemplate.update("UPDATE projects SET year = 2025 WHERE id = ?", proyecto);

        mockMvc.perform(get("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ano").value(2025))
                .andExpect(jsonPath("$.content[0].ubicacion.municipio").value("Barranquilla"))
                .andExpect(jsonPath("$.content[0].ubicacion.departamento").value("Atlántico"))
                .andExpect(jsonPath("$.content[0].autor.tipoAutor").value("estudiante"))
                .andExpect(jsonPath("$.content[0].creadoEl").exists());
    }

    @Test
    void elAdministradorFiltraPorAno() throws Exception {
        long proyecto = crearBorrador();
        jdbcTemplate.update("UPDATE projects SET year = 2025 WHERE id = ?", proyecto);

        mockMvc.perform(get("/api/v1/proyectos?ano=2025")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(get("/api/v1/proyectos?ano=2024")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    /**
     * Los tres niveles de zona recortan el mismo proyecto, porque el proyecto
     * solo guarda su municipio y el departamento y la región se deducen de él.
     */
    @Test
    void elCatalogoRecortaPorZonaEnLosTresNiveles() throws Exception {
        long proyecto = crearBorrador();
        ubicarEn(proyecto, "08001");

        catalogoFiltradoPor("municipioId=" + idDeMunicipio("08001"), 1);
        catalogoFiltradoPor("departamentoId=" + idDeDepartamento("08"), 1);
        catalogoFiltradoPor("regionId=" + idDeRegion("caribe"), 1);

        // El nivel más fino manda: un municipio de otro departamento excluye.
        catalogoFiltradoPor("municipioId=" + idDeMunicipio("13001"), 0);
        catalogoFiltradoPor("departamentoId=" + idDeDepartamento("13"), 0);
    }

    /**
     * Filtrar por una región todavía cerrada devuelve cero, no el catálogo
     * entero. El recorte existe y no abarca ningún municipio, y son dos cosas
     * distintas: si se confundieran, elegir la Andina enseñaría todo.
     */
    @Test
    void unaRegionCerradaDejaElCatalogoVacio() throws Exception {
        long proyecto = crearBorrador();
        ubicarEn(proyecto, "08001");

        catalogoFiltradoPor("regionId=" + idDeRegion("andina"), 0);
        catalogoFiltradoPor("estado=borrador", 1);
    }

    // ----- Origen académico -------------------------------------------------

    /**
     * Los cuatro niveles académicos recortan el mismo proyecto, porque el
     * proyecto solo guarda su grupo y la asignatura, la facultad y la entidad se
     * deducen subiendo por él. Es la contraparte de la zona: allí se baja desde
     * la región, aquí se sube desde el grupo.
     */
    @Test
    void elCatalogoRecortaPorLosCuatroNivelesAcademicos() throws Exception {
        crearBorrador();

        catalogoFiltradoPor("grupoId=" + grupoId, 1);
        catalogoFiltradoPor("asignaturaId=" + idDeAsignaturaDelGrupo(), 1);
        catalogoFiltradoPor("facultadId=" + idDeFacultadDelGrupo(), 1);
        catalogoFiltradoPor("entidadId=" + idDeEntidadDelGrupo(), 1);

        catalogoFiltradoPor("entidadId=999999", 0);
        catalogoFiltradoPor("asignaturaId=999999", 0);
    }

    /**
     * Un proyecto sin grupo declarado sale en el catálogo mientras no se recorte
     * por origen, y desaparece en cuanto se recorta. El cruce académico es por la
     * izquierda para que lo primero siga siendo cierto —el administrador tiene
     * que poder encontrar justo lo que está a medio llenar— y esta prueba fija
     * que eso no se lleve por delante lo segundo.
     */
    @Test
    void unProyectoSinGrupoSaleSoloMientrasNoSeRecortePorOrigen() throws Exception {
        datos.crearProyecto("PRY-2026-0900", "Proyecto sin anclaje académico", autorId, "borrador");

        catalogoFiltradoPor("estado=borrador", 1);
        catalogoFiltradoPor("entidadId=" + idDeEntidadDelGrupo(), 0);
    }

    /** El origen se suma al resto de recortes en vez de sustituirlos. */
    @Test
    void elOrigenAcademicoSeCombinaConLaZona() throws Exception {
        long proyecto = crearBorrador();
        ubicarEn(proyecto, "08001");
        Long entidad = idDeEntidadDelGrupo();

        catalogoFiltradoPor("entidadId=" + entidad + "&departamentoId=" + idDeDepartamento("08"), 1);
        catalogoFiltradoPor("entidadId=" + entidad + "&departamentoId=" + idDeDepartamento("13"), 0);
    }

    // ----- Buscador ---------------------------------------------------------

    /** «cienaga» tiene que encontrar «Ciénaga», y «CIENAGA» también. */
    @Test
    void elBuscadorIgnoraTildesYMayusculas() throws Exception {
        datos.crearProyecto("PRY-2026-0901", "Monitoreo de la Ciénaga Grande", autorId, "borrador");

        buscando("cienaga", 1);
        buscando("CIENAGA", 1);
        buscando("Ciénaga", 1);
        buscando("CIÉNAGA", 1);
        buscando("manglar", 0);
    }

    /**
     * El buscador entra en la cadena académica y en la ubicación, no solo en el
     * título. Son los dos anclajes del proyecto y los dos tienen que ser
     * buscables: de dónde sale y dónde se aplica.
     */
    @Test
    void elBuscadorEncuentraPorEntidadYPorUbicacion() throws Exception {
        long proyecto = crearBorrador();
        // Un borrador nace sin municipio —lo declara la ficha más tarde—, así
        // que hay que ubicarlo para poder buscarlo por dónde se aplica.
        ubicarEn(proyecto, "47001");

        buscando("ingenieria", 1);
        buscando("universidad del magdalena", 1);
        buscando("santa marta", 1);
        buscando("cartagena", 0);
    }

    /**
     * El orden es la taxonomía y no la fecha. Buscar «Santa Marta» pone delante
     * al proyecto que la lleva en el título y detrás al que solo se aplica allí:
     * los dos hablan de Santa Marta, pero no valen lo mismo.
     *
     * <p>El de ubicación se crea como el más reciente a propósito. Si el orden
     * siguiera siendo por fecha, saldría primero, y entonces esta prueba pasaría
     * con un ranking que no existe.
     */
    @Test
    void elBuscadorOrdenaPorLaTaxonomiaYNoPorLaFecha() throws Exception {
        long porUbicacion = datos.crearProyecto(
                "PRY-2026-0903", "Vigilancia entomológica del dengue", autorId, "borrador", 1);
        long porTitulo = datos.crearProyecto(
                "PRY-2026-0902", "Movilidad urbana en Santa Marta", autorId, "borrador", 40);
        ubicarEn(porUbicacion, "47001");
        // Fuera de Santa Marta: si no, casaría también por ubicación y el orden
        // no distinguiría un escalón del otro.
        ubicarEn(porTitulo, "08001");

        mockMvc.perform(get("/api/v1/proyectos")
                        .param("texto", "santa marta")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-2026-0902"))
                .andExpect(jsonPath("$.content[1].codigo").value("PRY-2026-0903"));
    }

    /**
     * Los comodines del {@code LIKE} son texto que se busca, no sintaxis.
     *
     * <p>Buscar «%» tiene que encontrar el proyecto que lleva un «%» en el
     * título, y <strong>solo ese</strong>. Sin escapar, el «%» sería el comodín
     * «cualquier cosa» y devolvería los dos: el catálogo entero justo cuando se
     * le pide algo muy concreto. Por eso la comprobación no es «cero», es «uno de
     * dos».
     */
    @Test
    void losComodinesSeBuscanComoTexto() throws Exception {
        datos.crearProyecto("PRY-2026-0904", "Cobertura del 100% de la red", autorId, "borrador");
        datos.crearProyecto("PRY-2026-0905", "Riego por goteo en zona rural", autorId, "borrador");

        buscando("100%", 1);
        buscando("%", 1);
        // Ningún título lleva un guion bajo, así que el otro comodín no devuelve
        // nada. Sin escapar valdría por cualquier letra y devolvería los dos.
        buscando("_", 0);
    }

    /**
     * El buscador llega hasta los escalones de abajo: palabras clave y resumen.
     *
     * <p>Las palabras clave se guardan como arreglo y no como texto, así que la
     * consulta tiene que juntarlas antes de comparar. Sin esta prueba el fallo no
     * se ve: los escalones de arriba responden bien y solo revienta cuando la
     * consulta llega al de abajo, que es exactamente lo que pasó.
     */
    @Test
    void elBuscadorLlegaHastaLasPalabrasClaveYElResumen() throws Exception {
        long proyecto = datos.crearProyecto(
                "PRY-2026-0907", "Título que no dice nada", autorId, "borrador");
        jdbcTemplate.update("""
                UPDATE projects
                   SET keywords = ARRAY['salinización', 'suelos'],
                       summary = 'Un resumen que menciona el manglar y nada más.'
                 WHERE id = ?
                """, proyecto);

        // Estas dos solo están en las palabras clave, que se guardan sueltas en
        // un arreglo: si la consulta no las junta antes de comparar, revienta.
        buscando("salinizacion", 1);
        buscando("suelos", 1);
        // Esta solo está en el resumen, el escalón más bajo de la escalera.
        buscando("manglar", 1);
        buscando("cartagena", 0);
    }

    /** Un buscador en blanco no recorta nada; no es lo mismo que no encontrar. */
    @Test
    void unBuscadorEnBlancoNoRecorta() throws Exception {
        datos.crearProyecto("PRY-2026-0906", "Riego por goteo en zona rural", autorId, "borrador");

        buscando("", 1);
        buscando("   ", 1);
    }

    // ----- Utilidades -------------------------------------------------------

    private void buscando(String texto, int esperados) throws Exception {
        mockMvc.perform(get("/api/v1/proyectos")
                        .param("texto", texto)
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(esperados));
    }

    private Long idDeAsignaturaDelGrupo() {
        return jdbcTemplate.queryForObject(
                "SELECT subject_id FROM academic_groups WHERE id = ?", Long.class, grupoId);
    }

    private Long idDeFacultadDelGrupo() {
        return jdbcTemplate.queryForObject(
                "SELECT faculty_id FROM subjects WHERE id = ?", Long.class, idDeAsignaturaDelGrupo());
    }

    private Long idDeEntidadDelGrupo() {
        return jdbcTemplate.queryForObject(
                "SELECT university_id FROM faculties WHERE id = ?", Long.class,
                idDeFacultadDelGrupo());
    }

    private void catalogoFiltradoPor(String consulta, int esperados) throws Exception {
        mockMvc.perform(get("/api/v1/proyectos?" + consulta)
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(esperados));
    }

    /** Lleva el proyecto a un estado sin pasar por el flujo, que aquí no se prueba. */
    private void enEstado(long proyectoId, String estado) {
        jdbcTemplate.update("UPDATE projects SET status = ? WHERE id = ?", estado, proyectoId);
    }

    private void ubicarEn(long proyectoId, String codigoDaneDelMunicipio) {
        jdbcTemplate.update(
                "UPDATE projects SET municipality_id = ? WHERE id = ?",
                idDeMunicipio(codigoDaneDelMunicipio), proyectoId);
    }

    private Long idDeMunicipio(String codigoDane) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = ?", Long.class, codigoDane);
    }

    private Long idDeDepartamento(String codigoDane) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM departments WHERE dane_code = ?", Long.class, codigoDane);
    }

    private Long idDeRegion(String clave) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM regions WHERE slug = ?", Long.class, clave);
    }

    private long crearBorrador() {
        ProjectEntity proyecto = proyectoService.crearBorrador(autorId, grupoId);
        return proyecto.getId();
    }

    private long crearGrupoHermano(boolean activo) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO academic_groups (subject_id, name, code, term, active)
                SELECT subject_id, 'Grupo 2', 'G2', '2026-1', ?
                  FROM academic_groups
                 WHERE id = ?
                RETURNING id
                """, Long.class, activo, grupoId);
    }

    private Long grupoDelProyecto(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT group_id FROM projects WHERE id = ?", Long.class, proyectoId);
    }

    /**
     * La versión que el servidor tiene ahora mismo, leída como la lee un cliente
     * de verdad: con un GET previo.
     *
     * <p>Existe porque guardar exige declarar qué versión se leyó. Sacarla de la
     * base con un SELECT sería más corto pero probaría otra cosa: el recorrido
     * real es leer y luego escribir, y es ese el que tiene que quedar fijado.
     */
    private String versionDe(long proyectoId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(
                        get("/api/v1/proyectos/" + proyectoId)
                                .header("Authorization", "Bearer " + acceso(AUTOR)))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString())
                .get("actualizadoEl").asText();
    }

    private void rechazarGrupoConNivelInactivo(
            long proyectoId, long grupoNuevo, String tabla, Long nivelId) throws Exception {
        jdbcTemplate.update("UPDATE " + tabla + " SET active = FALSE WHERE id = ?", nivelId);
        try {
            mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                            .header("Authorization", "Bearer " + acceso(AUTOR))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"grupoId\":\"" + grupoNuevo + "\","
                                    + "\"actualizadoEl\":\"" + versionDe(proyectoId) + "\"}"))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.message").value(
                            org.hamcrest.Matchers.containsString("desactivado")));
        } finally {
            jdbcTemplate.update("UPDATE " + tabla + " SET active = TRUE WHERE id = ?", nivelId);
        }
    }

    private void completarFicha(long proyectoId) throws Exception {
        Long categoriaId = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = 'ing'", Long.class);
        Long tipoId = jdbcTemplate.queryForObject(
                "SELECT id FROM project_types LIMIT 1", Long.class);

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Monitoreo de la calidad del agua en la ciénaga",
                                 "categoriaId":"%d","tipoId":"%d",
                                 "resumen":"Resumen suficiente para la ficha mínima.",
                                 "planteamientoProblema":"El problema regional está descrito aquí.",
                                 "objetivoGeneral":"Caracterizar la calidad del agua.",
                                 "objetivosEspecificos":["Levantar información primaria"],
                                 "metodologia":"Muestreo por estaciones fijas.",
                                 "palabrasClave":["agua","ciénaga"],
                                 "autorizaPublicacion":true,
                                 "actualizadoEl":"%s"}
                """.formatted(categoriaId, tipoId, versionDe(proyectoId))))
                .andExpect(status().isOk());

        declararOds(proyectoId, AUTOR);
    }

    private void declararOds(long proyectoId, String correo) throws Exception {
        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/ods")
                        .header("Authorization", "Bearer " + acceso(correo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"versionEsperada":null,"contribuciones":[
                                  {"numeroOds":6,"principal":true,
                                   "contribucion":"Mejora el conocimiento y cuidado del agua."}
                                ]}
                                """))
                .andExpect(status().isOk());
    }

    /**
     * Aquí la versión se lee de la base y no con un GET, al revés que en
     * {@link #versionDe(long)}.
     *
     * <p>Quien usa este ayudante prueba cuentas suspendidas y tokens emitidos
     * antes de un cambio de rol: pedir la versión por HTTP obligaría a entrar de
     * nuevo, y entrar es justo lo que esas cuentas no pueden hacer. Además
     * estropearía el montaje, que usa el token viejo a propósito para comprobar
     * que el servidor revalida contra la base y no contra lo que dice el token.
     */
    private void actualizarTitulo(long proyectoId, String token, String titulo, int estadoEsperado)
            throws Exception {
        Instant version = jdbcTemplate.queryForObject(
                "SELECT updated_at FROM projects WHERE id = ?", Instant.class, proyectoId);
        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"" + titulo + "\","
                                + "\"actualizadoEl\":\"" + version + "\"}"))
                .andExpect(status().is(estadoEsperado));
    }

    @Test
    void elListadoRevalidaElAdministradorYElDetalleAjenoNoRevelaExistencia() throws Exception {
        long proyectoAjeno = crearBorrador();
        String tokenEmitidoComoAdministrador = acceso(ADMIN);

        jdbcTemplate.update("UPDATE users SET suspension = 'total' WHERE id = ?", adminId);
        mockMvc.perform(get("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoAjeno)
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isForbidden());

        jdbcTemplate.update("UPDATE users SET suspension = 'ninguna' WHERE id = ?", adminId);
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", adminId);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = 'ESTUDIANTE'
                """, adminId);

        mockMvc.perform(get("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoAjeno)
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/proyectos/999999")
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isNotFound());
    }

    // ----- Archivado lógico (RN-007) ----------------------------------------

    @Test
    void elAutorArchivaSuBorradorYLiberaCupoDeBorradores() throws Exception {
        long borradorId = crearBorrador();
        String tokenAutor = acceso(AUTOR);

        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.borradores").value(1));

        mockMvc.perform(post("/api/v1/proyectos/" + borradorId + "/archivado")
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("archivado"));

        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.borradores").value(0));

        Integer filasHistorial = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_status_history
                WHERE project_id = ? AND previous_status = 'borrador'
                  AND new_status = 'archivado' AND changed_by = ?
                """, Integer.class, borradorId, autorId);
        assertThat(filasHistorial).isOne();
    }

    @Test
    void elAutorArchivaUnProyectoDevueltoPeroNoUnoEnviadoNiAjeno() throws Exception {
        long devueltoId = datos.crearProyecto("PRY-2026-9101", "Devuelto", autorId, "devuelto");
        long enviadoId = datos.crearProyecto("PRY-2026-9102", "Enviado", autorId, "enviado");
        long ajenoId = datos.crearProyecto("PRY-2026-9103", "Ajeno", otroAutorId, "borrador");
        String tokenAutor = acceso(AUTOR);

        mockMvc.perform(post("/api/v1/proyectos/" + devueltoId + "/archivado")
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("archivado"));

        // Ya archivado: 409 Conflicto de estado.
        mockMvc.perform(post("/api/v1/proyectos/" + devueltoId + "/archivado")
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isConflict());

        // Enviado ya está en manos del administrador: el autor recibe 409.
        mockMvc.perform(post("/api/v1/proyectos/" + enviadoId + "/archivado")
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isConflict());

        // Ajeno: RN-003, 404 sin filtrar existencia.
        mockMvc.perform(post("/api/v1/proyectos/" + ajenoId + "/archivado")
                        .header("Authorization", "Bearer " + tokenAutor))
                .andExpect(status().isNotFound());

        // Sin sesión: 401.
        mockMvc.perform(post("/api/v1/proyectos/" + enviadoId + "/archivado"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elAdministradorPuedeArchivarUnProyectoEnviado() throws Exception {
        long enviadoId = datos.crearProyecto("PRY-2026-9104", "Enviado admin", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + enviadoId + "/archivado")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("archivado"));

        mockMvc.perform(post("/api/v1/proyectos/" + enviadoId + "/archivado")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isConflict());
    }

    /** Inserta el adjunto por SQL: aquí se prueba el envío, no la subida. */
    private void adjuntarDocumento(long proyectoId) {
        jdbcTemplate.update("""
                INSERT INTO attachments (project_id, uploaded_by, original_name, stored_name,
                                         content_type, size, is_public, created_at, updated_at)
                VALUES (?, ?, 'documento-principal.pdf', ?, 'application/pdf', 2048, FALSE, ?, ?)
                """, proyectoId, autorId, java.util.UUID.randomUUID().toString(),
                Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }
}
