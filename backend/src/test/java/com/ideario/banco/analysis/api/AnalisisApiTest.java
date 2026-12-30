package com.ideario.banco.analysis.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.support.MotorDeAnalisisDeterminista;
import com.ideario.banco.support.MotorDeterministaDePruebas;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Recorrido HTTP de los cinco endpoints del análisis (bloque 2.A).
 *
 * <p>El motor es el determinista: la suite no llama a ningún proveedor externo.
 * Lo que se comprueba aquí no son las piezas —cada una tiene su prueba— sino el
 * camino completo: códigos de estado, autorización por rol y lo que acaba
 * escrito en la base.
 */
@Import(MotorDeterministaDePruebas.class)
class AnalisisApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String SUPERIOR = "super.uno@ideario.co";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MotorDeAnalisisDeterminista motor;

    private long superiorId;
    private long adminId;
    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        superiorId = datos.crearUsuario(
                SUPERIOR, "Super Uno", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");

        jdbcTemplate.update("""
                UPDATE users SET superadmin = TRUE, superadmin_granted_by = ?,
                                 superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, superiorId, superiorId);

        motor.vaciar();
        fijarModo("manual");
    }

    // ----- GET /configuracion/analisis ---------------------------------------

    @Test
    void elSistemaArrancaEnManualYLoDice() throws Exception {
        mockMvc.perform(get("/api/v1/configuracion/analisis")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modo").value("manual"));
    }

    @Test
    void unAutorNoVeLaConfiguracionDelAnalisis() throws Exception {
        mockMvc.perform(get("/api/v1/configuracion/analisis")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    // ----- PUT /configuracion/analisis ---------------------------------------

    @Test
    void elNivelSuperiorCambiaElModoConfirmandoLaContrasena() throws Exception {
        cambiarModo(SUPERIOR, "{\"modo\":\"semiautomatico\",\"password\":\"" + PASSWORD + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modo").value("semiautomatico"));

        assertThat(modoGuardado()).isEqualTo("semiautomatico");
    }

    @Test
    void unAdministradorNormalNoPuedeEncenderLaIa() throws Exception {
        // Entregar decisiones a una máquina es exclusivo del nivel superior. El
        // @PreAuthorize solo puede exigir ADMINISTRADOR, que es lo que este es.
        cambiarModo(ADMIN, "{\"modo\":\"automatico\",\"password\":\"" + PASSWORD + "\"}")
                .andExpect(status().isForbidden());

        assertThat(modoGuardado()).isEqualTo("manual");
    }

    @Test
    void sinConfirmarLaContrasenaNoSeCambiaElModo() throws Exception {
        cambiarModo(SUPERIOR, "{\"modo\":\"automatico\",\"password\":\"la-que-no-es\"}")
                .andExpect(status().isForbidden());

        assertThat(modoGuardado()).isEqualTo("manual");
    }

    @Test
    void unModoDesconocidoSeRechazaConUnMensajeUtil() throws Exception {
        cambiarModo(SUPERIOR, "{\"modo\":\"telepatico\",\"password\":\"" + PASSWORD + "\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("semiautomatico")));
    }

    // ----- POST /proyectos/{id}/analisis -------------------------------------

    @Test
    void enModoManualLanzarElAnalisisSeRechazaExplicandoQueLaIaEstaApagada() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin IA", autorId, "enviado");

        lanzar(proyectoId, ADMIN)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("manual")));
    }

    @Test
    void enSemiautomaticoElLanzamientoDevuelveDoscientosDosYNoEsperaAlResultado() throws Exception {
        fijarModo("semiautomatico");
        motor.devolviendo(rubricaCompleta());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con IA", autorId, "enviado");

        lanzar(proyectoId, ADMIN)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.estado").value("pendiente"))
                .andExpect(jsonPath("$.id").isString());

        esperarAQueTermine(proyectoId);
        assertThat(estadoDelAnalisis(proyectoId)).isEqualTo("completado");
    }

    @Test
    void noSeLanzanDosAnalisisALaVezSobreElMismoProyecto() throws Exception {
        fijarModo("semiautomatico");
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con IA", autorId, "enviado");
        jdbcTemplate.update("""
                INSERT INTO project_analyses (project_id, status, created_at, updated_at)
                VALUES (?, 'en_proceso', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, proyectoId);

        lanzar(proyectoId, ADMIN).andExpect(status().isConflict());
    }

    @Test
    void unAutorNoPuedeLanzarElAnalisisDeSuPropioProyecto() throws Exception {
        fijarModo("semiautomatico");
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");

        lanzar(proyectoId, AUTOR).andExpect(status().isForbidden());
    }

    @Test
    void unAnonimoNoPuedeLanzarElAnalisis() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/analisis"))
                .andExpect(status().isUnauthorized());
    }

    // ----- GET /proyectos/{id}/analisis --------------------------------------

    @Test
    void unProyectoSinAnalisisEsCuatrocientosCuatro() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin analizar", autorId, "enviado");

        consultar(proyectoId, ADMIN).andExpect(status().isNotFound());
    }

    @Test
    void elAnalisisCompletadoSeConsultaConSuCosteYSuModelo() throws Exception {
        fijarModo("semiautomatico");
        motor.devolviendo(rubricaCompleta());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con IA", autorId, "enviado");
        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);

        consultar(proyectoId, ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("completado"))
                .andExpect(jsonPath("$.editado").value(false))
                .andExpect(jsonPath("$.modelo").value("motor-determinista"))
                .andExpect(jsonPath("$.versionDelPrompt").value("rubrica-v1"))
                .andExpect(jsonPath("$.resultado").isNotEmpty());
    }

    @Test
    void sinMotorConectadoElAnalisisFallaConUnMotivoComprensible() throws Exception {
        fijarModo("semiautomatico");
        motor.apagado("El análisis por IA no tiene ningún proveedor conectado.");
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin proveedor", autorId, "enviado");

        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);

        consultar(proyectoId, ADMIN)
                .andExpect(jsonPath("$.estado").value("fallido"))
                .andExpect(jsonPath("$.motivoDelFallo").value(
                        org.hamcrest.Matchers.containsString("proveedor conectado")));
    }

    // ----- PUT /analisis/{id}/edicion ----------------------------------------

    @Test
    void laEdicionConservaElOriginalRecuperable() throws Exception {
        fijarModo("semiautomatico");
        motor.devolviendo(rubricaCompleta());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Editable", autorId, "enviado");
        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);
        long analisisId = idDelAnalisis(proyectoId);

        mockMvc.perform(put("/api/v1/analisis/" + analisisId + "/edicion")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rubricaEditada()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.editado").value(true))
                .andExpect(jsonPath("$.editadoPor").value(String.valueOf(adminId)))
                .andExpect(jsonPath("$.resultado").value(
                        org.hamcrest.Matchers.containsString("Corregido a mano")))
                .andExpect(jsonPath("$.resultadoOriginal").value(
                        org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString("Corregido a mano"))));
    }

    @Test
    void noSePuedeEditarUnAnalisisQueNoSeCompleto() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Fallido", autorId, "enviado");
        Long analisisId = jdbcTemplate.queryForObject("""
                INSERT INTO project_analyses (project_id, status, failure_reason,
                                              created_at, updated_at)
                VALUES (?, 'fallido', 'El proveedor no respondió',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, proyectoId);

        mockMvc.perform(put("/api/v1/analisis/" + analisisId + "/edicion")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rubricaEditada()))
                .andExpect(status().isConflict());
    }

    @Test
    void unaEdicionConOtroFormatoSeRechaza() throws Exception {
        fijarModo("semiautomatico");
        motor.devolviendo(rubricaCompleta());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Editable", autorId, "enviado");
        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);

        mockMvc.perform(put("/api/v1/analisis/" + idDelAnalisis(proyectoId) + "/edicion")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dimensiones\":\"esto no es una lista de dimensiones\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    // ----- Modo automático ---------------------------------------------------

    @Test
    void enAutomaticoLaDecisionQuedaMarcadaYApuntaAlAnalisis() throws Exception {
        fijarModo("automatico");
        motor.devolviendo(rubricaCompleta());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Decidido solo", autorId, "enviado");

        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);
        esperarAQueSeDecida(proyectoId);

        long analisisId = idDelAnalisis(proyectoId);
        assertThat(contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ? "
                + "AND automated = TRUE AND analysis_id = " + analisisId, proyectoId)).isOne();
        assertThat(contar("SELECT COUNT(*) FROM project_status_history WHERE project_id = ? "
                + "AND automated = TRUE", proyectoId)).isOne();
        assertThat(estadoDelProyecto(proyectoId)).isEqualTo("aprobado");
    }

    @Test
    void enAutomaticoUnaRubricaFlojaDevuelveElProyectoConAlgoQueCorregir() throws Exception {
        // El modelo dice que no está seguro. Ni así rechaza: devuelve, que es
        // reversible y deja a una persona de vuelta en el circuito.
        fijarModo("automatico");
        motor.devolviendo(rubricaConConfianzaBaja());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Dudoso", autorId, "enviado");

        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);
        esperarAQueSeDecida(proyectoId);

        assertThat(estadoDelProyecto(proyectoId)).isEqualTo("devuelto");
        assertThat(contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ? "
                + "AND decision = 'devuelto' AND automated = TRUE", proyectoId)).isOne();
        // Devolver sin decir qué corregir deja al autor sin nada que hacer.
        assertThat(contar("SELECT COUNT(*) FROM project_observations WHERE project_id = ?",
                proyectoId)).isOne();
    }

    @Test
    void enSemiautomaticoElAnalisisNoDecideNada() throws Exception {
        fijarModo("semiautomatico");
        motor.devolviendo(rubricaCompleta());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Para revisar", autorId, "enviado");

        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);

        assertThat(estadoDelProyecto(proyectoId)).isEqualTo("enviado");
        assertThat(contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ?",
                proyectoId)).isZero();
    }

    @Test
    void elHistorialDistingueLaDecisionAutomaticaDeLaHumana() throws Exception {
        fijarModo("automatico");
        motor.devolviendo(rubricaCompleta());
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Auditable", autorId, "enviado");

        lanzar(proyectoId, ADMIN).andExpect(status().isAccepted());
        esperarAQueTermine(proyectoId);
        esperarAQueSeDecida(proyectoId);

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/historial")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                // Las dos primeras filas las escribió el autor al crear y enviar.
                .andExpect(jsonPath("$[0].automatica").value(false))
                .andExpect(jsonPath("$[2].estadoNuevo").value("aprobado"))
                .andExpect(jsonPath("$[2].automatica").value(true));
    }

    // ----- Utilidades --------------------------------------------------------

    private ResultActions lanzar(long proyectoId, String correo) throws Exception {
        return mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/analisis")
                .header("Authorization", "Bearer " + acceso(correo)));
    }

    private ResultActions consultar(long proyectoId, String correo) throws Exception {
        return mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/analisis")
                .header("Authorization", "Bearer " + acceso(correo)));
    }

    private ResultActions cambiarModo(String correo, String cuerpo) throws Exception {
        return mockMvc.perform(put("/api/v1/configuracion/analisis")
                .header("Authorization", "Bearer " + acceso(correo))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private void fijarModo(String modo) {
        jdbcTemplate.update(
                "UPDATE analysis_settings SET mode = ? WHERE faculty_id IS NULL", modo);
    }

    private String modoGuardado() {
        return jdbcTemplate.queryForObject(
                "SELECT mode FROM analysis_settings WHERE faculty_id IS NULL", String.class);
    }

    /**
     * El análisis corre fuera del hilo de la petición, así que la prueba espera
     * a que llegue a un estado terminal en vez de dar por hecho que ya está.
     */
    private void esperarAQueTermine(long proyectoId) throws InterruptedException {
        esperarA(() -> {
            String estado = estadoDelAnalisis(proyectoId);
            return "completado".equals(estado) || "fallido".equals(estado);
        }, "el análisis del proyecto " + proyectoId + " no terminó");
    }

    private void esperarAQueSeDecida(long proyectoId) throws InterruptedException {
        esperarA(() -> contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ?",
                proyectoId) > 0, "la decisión automática no se aplicó");
    }

    private static void esperarA(java.util.function.BooleanSupplier condicion, String queja)
            throws InterruptedException {
        for (int intento = 0; intento < 100; intento++) {
            if (condicion.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError(queja);
    }

    private String estadoDelAnalisis(long proyectoId) {
        List<String> estados = jdbcTemplate.queryForList(
                "SELECT status FROM project_analyses WHERE project_id = ? ORDER BY id DESC",
                String.class, proyectoId);
        return estados.isEmpty() ? null : estados.get(0);
    }

    private long idDelAnalisis(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM project_analyses WHERE project_id = ? ORDER BY id DESC LIMIT 1",
                Long.class, proyectoId);
    }

    private String estadoDelProyecto(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId);
    }

    private int contar(String consulta, Object... argumentos) {
        Integer total = jdbcTemplate.queryForObject(consulta, Integer.class, argumentos);
        return total == null ? 0 : total;
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }

    /** Las seis dimensiones valoradas con confianza alta: el caso que aprueba. */
    private static String rubricaCompleta() {
        return rubrica("alta");
    }

    /** Las seis valoradas pero sin seguridad: el caso que devuelve. */
    private static String rubricaConConfianzaBaja() {
        return rubrica("baja");
    }

    private static String rubrica(String confianza) {
        StringBuilder json = new StringBuilder("{\"dimensiones\":[");
        DimensionDeRubrica[] todas = DimensionDeRubrica.values();

        for (int i = 0; i < todas.length; i++) {
            json.append("""
                    {"dimension":"%s","estado":"valorada","valoracion":"Valoración de %s",
                     "hallazgos":[{"observacion":"La metodología se apoya en la ficha",
                                   "origenTipo":"campo_de_ficha",
                                   "origenReferencia":"titulo"}],
                     "recomendaciones":["Detallar el muestreo"],"confianza":"%s"}
                    """.formatted(todas[i].clave(), todas[i].clave(), confianza));
            if (i < todas.length - 1) {
                json.append(',');
            }
        }
        return json.append("]}").toString();
    }

    /** Edición del administrador, en el mismo esquema que el original. */
    private static String rubricaEditada() {
        StringBuilder json = new StringBuilder(
                "{\"versionDelPrompt\":\"rubrica-v1\",\"modelo\":\"motor-determinista\","
                        + "\"dimensiones\":[");
        DimensionDeRubrica[] todas = DimensionDeRubrica.values();

        for (int i = 0; i < todas.length; i++) {
            json.append("""
                    {"dimension":"%s","estado":"VALORADA","valoracion":"Corregido a mano",
                     "hallazgos":[],"recomendaciones":[],"confianza":"ALTA"}
                    """.formatted(todas[i].name()));
            if (i < todas.length - 1) {
                json.append(',');
            }
        }
        return json.append("]}").toString();
    }
}
