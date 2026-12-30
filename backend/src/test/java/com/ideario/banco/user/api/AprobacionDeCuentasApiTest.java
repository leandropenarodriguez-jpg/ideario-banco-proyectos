package com.ideario.banco.user.api;

import static org.assertj.core.api.Assertions.assertThat;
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

/** Aprobación de cuentas de profesor (RF-007, RF-008). */
class AprobacionDeCuentasApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String PROFESOR = "hernan.maestre@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long adminId;
    private long profesorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        profesorId = datos.crearUsuario(
                PROFESOR, "Hernán Maestre", PASSWORD, RoleName.PROFESOR, true, "pendiente");
        datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    void unProfesorPendienteNoEntraYTrasAprobarloSi() throws Exception {
        // Antes: el mismo 401 genérico que cualquier otro fallo de acceso. Que
        // la cuenta exista pero esté pendiente no se puede deducir de aquí.
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(PROFESOR)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Correo o contraseña incorrectos"));

        aprobar(profesorId, true).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCuenta").value("aprobada"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(PROFESOR)))
                .andExpect(status().isOk());
    }

    @Test
    void unaCuentaRechazadaSigueSinPoderEntrar() throws Exception {
        aprobar(profesorId, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoCuenta").value("rechazada"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(PROFESOR)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unaCuentaYaResueltaNoSeVuelveAResolver() throws Exception {
        aprobar(profesorId, true).andExpect(status().isOk());

        aprobar(profesorId, false).andExpect(status().isConflict());
    }

    @Test
    void quedaConstanciaDeQuienAprobo() throws Exception {
        aprobar(profesorId, true).andExpect(status().isOk());

        Integer registros = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM account_audit_log
                 WHERE actor_id = ? AND target_user_id = ? AND action = 'cuenta_aprobada'
                """, Integer.class, adminId, profesorId);
        assertThat(registros).isOne();

        Integer resuelta = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM users
                 WHERE id = ? AND approved_by = ? AND approved_at IS NOT NULL
                """, Integer.class, profesorId, adminId);
        assertThat(resuelta).isOne();
    }

    @Test
    void unAutorNoPuedeAprobarCuentas() throws Exception {
        mockMvc.perform(post("/api/v1/cuentas/" + profesorId + "/aprobacion")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aprobar\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAnonimoNoPuedeAprobarCuentas() throws Exception {
        mockMvc.perform(post("/api/v1/cuentas/" + profesorId + "/aprobacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aprobar\":true}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unaCuentaInexistenteEsCuatrocientosCuatro() throws Exception {
        aprobar(999999L, true).andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions aprobar(long id, boolean aprobar)
            throws Exception {
        return mockMvc.perform(post("/api/v1/cuentas/" + id + "/aprobacion")
                .header("Authorization", "Bearer " + acceso(ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"aprobar\":" + aprobar + "}"));
    }

    private static String credenciales(String correo) {
        return "{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}";
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(correo)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }
}
