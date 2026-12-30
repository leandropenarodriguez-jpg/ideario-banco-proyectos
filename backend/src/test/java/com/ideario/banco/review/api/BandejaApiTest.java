package com.ideario.banco.review.api;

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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Bandeja de validación: la cola de trabajo del administrador (UC-03). */
class BandejaApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long autorId;
    private long adminId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    void laBandejaDevuelveLoMasAntiguoPrimero() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "El más reciente", autorId, "enviado", 2);
        datos.crearProyecto("PRY-2026-0002", "El más antiguo", autorId, "enviado", 30);
        datos.crearProyecto("PRY-2026-0003", "Intermedio", autorId, "en_revision", 10);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].titulo").value("El más antiguo"))
                .andExpect(jsonPath("$.content[1].titulo").value("Intermedio"))
                .andExpect(jsonPath("$.content[2].titulo").value("El más reciente"));
    }

    @Test
    void laBandejaExcluyeLoQueNoEsperaDecision() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "Esperando", autorId, "enviado", 5);
        datos.crearProyecto("PRY-2026-0002", "Borrador del autor", autorId, "borrador", 5);
        datos.crearProyecto("PRY-2026-0003", "Ya aprobado", autorId, "aprobado", 5);
        datos.crearProyecto("PRY-2026-0004", "Ya devuelto", autorId, "devuelto", 5);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].titulo").value("Esperando"));
    }

    @Test
    void cadaFilaTraeLoNecesarioParaDecidirSinAbrirla() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "Con todo", autorId, "enviado", 7);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-2026-0001"))
                .andExpect(jsonPath("$.content[0].autor").value("Laura Meza"))
                .andExpect(jsonPath("$.content[0].categoria").value("Ingeniería y Tecnología"))
                .andExpect(jsonPath("$.content[0].estado").value("enviado"))
                .andExpect(jsonPath("$.content[0].recibidoEl").exists())
                .andExpect(jsonPath("$.content[0].adjuntos").value(0));
    }

    @Test
    void unAutorNoPuedeVerLaBandeja() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAnonimoNoPuedeVerLaBandeja() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/validacion/bandeja"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void laBandejaNoConfiaEnUnRolAdministradorObsoletoDelToken() throws Exception {
        String tokenEmitidoComoAdministrador = acceso(ADMIN);

        jdbcTemplate.update("UPDATE users SET suspension = 'envio' WHERE id = ?", adminId);
        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isForbidden());

        jdbcTemplate.update("UPDATE users SET suspension = 'ninguna' WHERE id = ?", adminId);
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", adminId);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = 'ESTUDIANTE'
                """, adminId);

        mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isForbidden());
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
