package com.ideario.banco.review.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/** Decisión administrativa: aprobar, rechazar y devolver (UC-03, RN-005, RN-008). */
class DecisionApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProyectoService proyectoService;

    private long adminId;
    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    // ----- Observación obligatoria ------------------------------------------

    @Test
    void devolverSinObservacionSeRechaza() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin explicar", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"devuelto\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("observación")));
    }

    @Test
    void rechazarSinObservacionSeRechaza() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin explicar", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"rechazado\"}")
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unaObservacionEnBlancoNoCuentaComoObservacion() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin explicar", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"devuelto\",\"observacion\":\"   \"}")
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void aprobarNoExigeObservacion() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Correcto", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"aprobado\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("aprobado"));
    }

    // ----- Atomicidad --------------------------------------------------------

    @Test
    void laDecisionEscribeRevisionObservacionEHistorialDeUnaVez() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "A corregir", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"devuelto\",\"observacion\":\"Falta la metodología\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("devuelto"));

        assertThat(contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ? "
                + "AND reviewer_id = " + adminId + " AND decision = 'devuelto'", proyectoId)).isOne();
        assertThat(contar("SELECT COUNT(*) FROM project_observations WHERE project_id = ? "
                + "AND author_id = " + adminId, proyectoId)).isOne();
        assertThat(contar("SELECT COUNT(*) FROM project_status_history WHERE project_id = ? "
                + "AND previous_status = 'enviado' AND new_status = 'devuelto'", proyectoId)).isOne();
        assertThat(jdbcTemplate.queryForObject("""
                SELECT sdg_declaration_required FROM projects WHERE id = ?
                """, Boolean.class, proyectoId)).isFalse();
    }

    @Test
    void unaDecisionRechazadaNoDejaHistorialHuerfano() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Borrador", autorId, "borrador");
        int historialAntes = contar(
                "SELECT COUNT(*) FROM project_status_history WHERE project_id = ?", proyectoId);

        decidir(proyectoId, "{\"decision\":\"aprobado\"}")
                .andExpect(status().isConflict());

        assertThat(contar("SELECT COUNT(*) FROM project_status_history WHERE project_id = ?",
                proyectoId)).isEqualTo(historialAntes);
        assertThat(contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ?",
                proyectoId)).isZero();
    }

    @Test
    void unaDevolucionFallidaNoDejaLaObservacionSuelta() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Ya aprobado", autorId, "aprobado");

        decidir(proyectoId, "{\"decision\":\"devuelto\",\"observacion\":\"Algo que corregir\"}")
                .andExpect(status().isConflict());

        assertThat(contar("SELECT COUNT(*) FROM project_observations WHERE project_id = ?",
                proyectoId)).isZero();
    }

    // ----- Autorización ------------------------------------------------------

    @Test
    void unAutorNoPuedeDecidir() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAnonimoNoPuedeDecidir() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void decidirSobreUnProyectoInexistenteEsCuatrocientosCuatro() throws Exception {
        decidir(999999L, "{\"decision\":\"aprobado\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void elPermisoRetiradoEnBaseInvalidaElRolAdministradorDelToken() throws Exception {
        long proyectoId = datos.crearProyecto(
                "PRY-2026-PERMISO", "Permiso vigente", autorId, "enviado");
        String token = acceso(ADMIN);

        jdbcTemplate.update("UPDATE users SET active = FALSE WHERE id = ?", adminId);
        decidirConToken(proyectoId, token).andExpect(status().isForbidden());

        jdbcTemplate.update(
                "UPDATE users SET active = TRUE, suspension = 'envio' WHERE id = ?", adminId);
        decidirConToken(proyectoId, token).andExpect(status().isForbidden());

        jdbcTemplate.update("UPDATE users SET suspension = 'ninguna' WHERE id = ?", adminId);
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", adminId);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = 'ESTUDIANTE'
                """, adminId);
        decidirConToken(proyectoId, token).andExpect(status().isForbidden());

        assertThatThrownBy(() -> proyectoService.aplicarDecision(
                proyectoId, adminId, ProjectStatus.APROBADO))
                .isInstanceOf(DomainAccessDeniedException.class);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId))
                .isEqualTo("enviado");
        assertThat(contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ?", proyectoId))
                .isZero();
    }

    // ----- Tomar para revisar ------------------------------------------------

    @Test
    void tomarParaRevisarMueveAEnRevision() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Esperando", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/revision")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("en_revision"));

        assertThat(contar("SELECT COUNT(*) FROM project_status_history WHERE project_id = ? "
                + "AND previous_status = 'enviado' AND new_status = 'en_revision'", proyectoId))
                .isOne();
    }

    @Test
    void unAutorNoPuedeTomarParaRevisar() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/revision")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    // ----- Utilidades --------------------------------------------------------

    private org.springframework.test.web.servlet.ResultActions decidir(long proyectoId, String cuerpo)
            throws Exception {
        return mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                .header("Authorization", "Bearer " + acceso(ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private org.springframework.test.web.servlet.ResultActions decidirConToken(
            long proyectoId, String token) throws Exception {
        return mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"decision\":\"aprobado\"}"));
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
}
