package com.ideario.banco.review.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/** Publicación y retirada (UC-05, RN-006). */
class PublicacionApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long adminId;
    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD,
                RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    void publicarSinConsentimientoSeRechazaExplicandoPorQue() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin permiso", autorId, "aprobado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("consentimiento")));

        assertThat(estadoDe(proyectoId)).isEqualTo("aprobado");
    }

    @Test
    void publicarConConsentimientoMueveAPublicado() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con permiso", autorId, "aprobado");
        datos.otorgarConsentimiento(proyectoId, autorId);

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("publicado"));

        assertThat(contar("SELECT COUNT(*) FROM project_status_history WHERE project_id = ? "
                + "AND previous_status = 'aprobado' AND new_status = 'publicado'", proyectoId))
                .isOne();
    }

    @Test
    void noSePuedePublicarLoQueNoEstaAprobado() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Recién enviado", autorId, "enviado");
        datos.otorgarConsentimiento(proyectoId, autorId);

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isConflict());
    }

    @Test
    void retirarDevuelveAAprobado() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Publicado", autorId, "publicado");
        datos.otorgarConsentimiento(proyectoId, autorId);

        mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("aprobado"));
    }

    @Test
    void retirarNoBorraElConsentimientoPorqueEsEvidencia() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Publicado", autorId, "publicado");
        datos.otorgarConsentimiento(proyectoId, autorId);

        mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk());

        assertThat(contar("SELECT COUNT(*) FROM publication_consents WHERE project_id = ? "
                + "AND accepted", proyectoId)).isOne();
    }

    @Test
    void unAutorNoPuedePublicar() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "aprobado");
        datos.otorgarConsentimiento(proyectoId, autorId);

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAutorNoPuedeRetirar() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "publicado");

        mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unaSuspensionPosteriorAlLoginImpidePublicar() throws Exception {
        long proyectoId = datos.crearProyecto(
                "PRY-2026-SUSPENDIDO", "No publicable", autorId, "aprobado");
        datos.otorgarConsentimiento(proyectoId, autorId);
        String token = acceso(ADMIN);
        jdbcTemplate.update("UPDATE users SET suspension = 'total' WHERE id = ?", adminId);

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        assertThat(estadoDe(proyectoId)).isEqualTo("aprobado");
    }

    private String estadoDe(long proyectoId) {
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
}
