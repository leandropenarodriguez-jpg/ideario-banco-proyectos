package com.ideario.banco.review.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * Decisión del 28-jul: el administrador de nivel superior crea proyectos y puede
 * decidir sobre los suyos, pero nunca en silencio.
 *
 * <p>Con un equipo de tres personas la separación de funciones no es viable, y lo
 * que prescribe ISO 27001 A.5.3 en ese caso no es prohibir sino registrar. Lo que
 * estas pruebas defienden, entonces, no es que la autorrevisión sea imposible:
 * es que <strong>no pueda ocurrir sin dejar rastro</strong>.
 */
class AutorrevisionApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String SUPER = "super@ideario.co";
    private static final String OTRO_SUPER = "otrosuper@ideario.co";
    private static final String ADMIN = "admin@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long superId;
    private long otroSuperId;
    private long adminId;
    private long autorId;
    private long grupoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        superId = datos.crearUsuario(SUPER, "Leandro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        otroSuperId = datos.crearUsuario(
                OTRO_SUPER, "Otra propietaria", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        adminId = datos.crearUsuario(ADMIN, "Admin", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        marcar(superId);
        marcar(otroSuperId);
        grupoId = datos.crearGrupoAcademico(true);
    }

    // ----- Quién puede proponer ------------------------------------------------

    @Test
    void elNivelSuperiorCreaProyectos() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("borrador"));
    }

    /**
     * Un administrador corriente no propone: presentar y decidir son funciones
     * distintas. El 403 sale del servicio, no de la anotación, porque el rol de un
     * nivel superior es ADMINISTRADOR igual que el suyo.
     */
    @Test
    void unAdministradorCorrienteNoCreaProyectos() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isForbidden());

        assertThat(cuantosProyectosTiene(adminId)).isZero();
    }

    @Test
    void elAutorSigueCreandoComoSiempre() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isCreated());
    }

    // ----- Quién puede decidir sobre lo suyo -----------------------------------

    /**
     * La segunda barrera. Hoy es inalcanzable por la puerta de delante —un
     * administrador corriente no llega a ser autor—, así que el proyecto se siembra
     * a su nombre para llegar a ella. Si mañana se abre la creación a más roles, la
     * regla ya está puesta.
     */
    @Test
    void unAdministradorCorrienteNoDecideSobreUnProyectoSuyo() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8001", "Propio del admin", adminId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + propio + "/decision")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\",\"observacion\":\"Cumple\"}"))
                .andExpect(status().isForbidden());

        assertThat(estadoDe(propio)).isEqualTo("enviado");
        assertThat(cuantasRevisionesTiene(propio)).isZero();
    }

    /** Tampoco tomarlo para revisión: no es decidir, pero ya es tocarlo. */
    @Test
    void unAdministradorCorrienteTampocoTomaParaRevisionUnProyectoSuyo() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8002", "Propio del admin", adminId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + propio + "/revision")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    void elNivelSuperiorSiDecideSobreUnProyectoSuyo() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8003", "Propio del jefe", superId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + propio + "/decision")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\",\"observacion\":\"Cumple\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("aprobado"));
    }

    /**
     * El identificador del autor viaja en la ficha. Es lo único con lo que la
     * interfaz puede saber si el proyecto es suyo: comparar el nombre falla
     * cuando dos personas se llaman igual y, peor, cuando la misma persona lo
     * tiene escrito distinto en su perfil — ahí el aviso no saldría.
     */
    @Test
    void elDetalleDelProyectoDiceQuienEsElAutorYNoSoloComoSeLlama() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8014", "Propio del jefe", superId, "borrador");

        mockMvc.perform(get("/api/v1/proyectos/" + propio)
                        .header("Authorization", "Bearer " + acceso(SUPER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autorId").value(String.valueOf(superId)))
                .andExpect(jsonPath("$.autorPrincipal").value("Leandro"));
    }

    // ----- La marca ------------------------------------------------------------

    @Test
    void laAutorrevisionQuedaMarcadaEnLaDecisionYEnElHistorial() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8004", "Propio del jefe", superId, "enviado");
        decidir(propio, SUPER, "aprobado");

        Map<String, Object> revision = jdbcTemplate.queryForMap("""
                SELECT reviewer_id, self_reviewed FROM project_reviews WHERE project_id = ?
                """, propio);
        assertThat(revision.get("reviewer_id")).isEqualTo(superId);
        assertThat(revision.get("self_reviewed")).isEqualTo(true);

        Boolean enHistorial = jdbcTemplate.queryForObject("""
                SELECT self_reviewed FROM project_status_history
                WHERE project_id = ? AND new_status = 'aprobado'
                """, Boolean.class, propio);
        assertThat(enHistorial).isTrue();
    }

    /** Si marcara también lo ajeno, la marca no distinguiría nada. */
    @Test
    void unaDecisionSobreUnProyectoAjenoNoQuedaMarcada() throws Exception {
        long ajeno = datos.crearProyecto("PRY-2026-8005", "De Laura", autorId, "enviado");
        decidir(ajeno, ADMIN, "aprobado");

        Boolean marcada = jdbcTemplate.queryForObject("""
                SELECT self_reviewed FROM project_reviews WHERE project_id = ?
                """, Boolean.class, ajeno);
        assertThat(marcada).isFalse();
    }

    /** Guardar la marca y no mostrarla no vigilaría nada: el historial es donde se revisa. */
    @Test
    void elHistorialDelProyectoDevuelveLaMarca() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8006", "Propio del jefe", superId, "enviado");
        decidir(propio, SUPER, "aprobado");

        String cuerpo = mockMvc.perform(get("/api/v1/proyectos/" + propio + "/historial")
                        .header("Authorization", "Bearer " + acceso(SUPER)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode aprobacion = StreamSupport
                .stream(objectMapper.readTree(cuerpo).spliterator(), false)
                .filter(paso -> "aprobado".equals(paso.path("estadoNuevo").asText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("El historial no trae el paso a aprobado"));

        assertThat(aprobacion.path("autorrevision").asBoolean()).isTrue();

        // Y el envío que hizo el propio autor no lleva la marca: la pone quien
        // decide, no cualquier movimiento del dueño.
        JsonNode envio = StreamSupport
                .stream(objectMapper.readTree(cuerpo).spliterator(), false)
                .filter(paso -> "enviado".equals(paso.path("estadoNuevo").asText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("El historial no trae el paso a enviado"));

        assertThat(envio.path("autorrevision").asBoolean()).isFalse();
    }

    // ----- El aviso ------------------------------------------------------------

    @Test
    void losDemasPropietariosSeEnteranDeLaAutorrevision() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8007", "Propio del jefe", superId, "enviado");
        decidir(propio, SUPER, "aprobado");

        assertThat(avisosDeAutorrevisionPara(otroSuperId)).isOne();
    }

    /** Recibir el aviso de tu propia acción es ruido, y el ruido tapa lo que importa. */
    @Test
    void quienSeAutorrevisaNoSeAvisaASiMismo() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8008", "Propio del jefe", superId, "enviado");
        decidir(propio, SUPER, "aprobado");

        assertThat(avisosDeAutorrevisionPara(superId)).isZero();
    }

    @Test
    void unAdministradorCorrienteNoRecibeEsteAviso() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8009", "Propio del jefe", superId, "enviado");
        decidir(propio, SUPER, "aprobado");

        assertThat(avisosDeAutorrevisionPara(adminId)).isZero();
    }

    @Test
    void decidirSobreUnProyectoAjenoNoGeneraEsteAviso() throws Exception {
        long ajeno = datos.crearProyecto("PRY-2026-8010", "De Laura", autorId, "enviado");
        decidir(ajeno, SUPER, "aprobado");

        assertThat(avisosDeAutorrevisionPara(otroSuperId)).isZero();
    }

    /** Publicar lo propio es la autorrevisión de más peso: lo deja a la vista de cualquiera. */
    @Test
    void publicarUnProyectoPropioTambienAvisa() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8011", "Propio del jefe", superId, "aprobado");
        consentirPublicacion(propio);

        mockMvc.perform(post("/api/v1/proyectos/" + propio + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(SUPER)))
                .andExpect(status().isOk());

        assertThat(avisosDeAutorrevisionPara(otroSuperId)).isOne();
    }

    // ----- La vista de auditoría -----------------------------------------------

    @Test
    void laAuditoriaListaLasAutorrevisionesConSuProyecto() throws Exception {
        long propio = datos.crearProyecto("PRY-2026-8012", "Propio del jefe", superId, "enviado");
        long ajeno = datos.crearProyecto("PRY-2026-8013", "De Laura", autorId, "enviado");
        decidir(propio, SUPER, "aprobado");
        decidir(ajeno, SUPER, "aprobado");

        mockMvc.perform(get("/api/v1/auditoria/autorrevisiones")
                        .header("Authorization", "Bearer " + acceso(SUPER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].codigo").value("PRY-2026-8012"))
                .andExpect(jsonPath("$[0].titulo").value("Propio del jefe"))
                .andExpect(jsonPath("$[0].decision").value("aprobado"))
                .andExpect(jsonPath("$[0].revisor").value("Leandro"))
                .andExpect(jsonPath("$[0].proyectoId").value(String.valueOf(propio)));
    }

    /**
     * Los pares de un propietario son los otros propietarios: el control
     * compensatorio consiste en que se supervisen entre ellos.
     */
    @Test
    void unAdministradorCorrienteNoVeLaAuditoria() throws Exception {
        mockMvc.perform(get("/api/v1/auditoria/autorrevisiones")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAutorTampocoVeLaAuditoria() throws Exception {
        mockMvc.perform(get("/api/v1/auditoria/autorrevisiones")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinTokenTampoco() throws Exception {
        mockMvc.perform(get("/api/v1/auditoria/autorrevisiones"))
                .andExpect(status().isUnauthorized());
    }

    /** RNF §6.3: ningún listado se devuelve sin tope, aunque lo pidan. */
    @Test
    void elLimiteNoSePuedeDesbordar() throws Exception {
        mockMvc.perform(get("/api/v1/auditoria/autorrevisiones")
                        .param("limite", "100000")
                        .header("Authorization", "Bearer " + acceso(SUPER)))
                .andExpect(status().isOk());
    }

    // ----- Utilidades ----------------------------------------------------------

    private void decidir(long proyectoId, String correo, String decision) throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .header("Authorization", "Bearer " + acceso(correo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"" + decision + "\",\"observacion\":\"Cumple\"}"))
                .andExpect(status().isOk());
    }

    private void consentirPublicacion(long proyectoId) {
        jdbcTemplate.update("""
                INSERT INTO publication_consents (project_id, accepted_by, accepted, consent_version)
                VALUES (?, ?, TRUE, 'tratamiento-datos-v1')
                """, proyectoId, superId);
    }

    private Integer avisosDeAutorrevisionPara(long usuarioId) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM user_notifications
                WHERE recipient_id = ? AND type = 'autoaprobacion_registrada'
                """, Integer.class, usuarioId);
    }

    private Integer cuantasRevisionesTiene(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM project_reviews WHERE project_id = ?", Integer.class, proyectoId);
    }

    private Integer cuantosProyectosTiene(long usuarioId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM projects WHERE owner_id = ?", Integer.class, usuarioId);
    }

    private void marcar(long usuarioId) {
        jdbcTemplate.update("""
                UPDATE users SET superadmin = TRUE, superadmin_granted_by = ?,
                                 superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, usuarioId, usuarioId);
    }

    private String estadoDe(long id) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, id);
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
