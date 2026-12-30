package com.ideario.banco.user.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
import org.springframework.web.context.WebApplicationContext;

/** Bloque 1.F: capacidades exclusivas del administrador de nivel superior. */
class GestionDeCuentasApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String SUPER_UNO = "super.uno@ideario.co";
    private static final String SUPER_DOS = "super.dos@ideario.co";
    private static final String ADMIN_NORMAL = "admin.normal@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WebApplicationContext contexto;

    private long superUnoId;
    private long superDosId;
    private long adminNormalId;
    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        superUnoId = crearAdministrador(SUPER_UNO, "Super Uno");
        superDosId = crearAdministrador(SUPER_DOS, "Super Dos");
        adminNormalId = crearAdministrador(ADMIN_NORMAL, "Admin Normal");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");

        marcar(superUnoId);
        marcar(superDosId);
    }

    // ----- La marca no se concede desde la aplicación --------------------------

    /**
     * La comprobación central del bloque: se recorren TODAS las rutas que el
     * contexto tiene registradas y se exige que ninguna mencione la marca.
     */
    @Test
    void noExisteNingunaRutaQueOtorgueLaMarca() {
        // Por nombre: el actuator registra su propio HandlerMapping del mismo
        // tipo, así que pedirlo solo por clase es ambiguo.
        var mapeos = contexto.getBean(
                "requestMappingHandlerMapping",
                org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping.class);

        var rutas = mapeos.getHandlerMethods().keySet().stream()
                .map(Object::toString)
                .map(String::toLowerCase)
                .toList();

        assertThat(rutas).isNotEmpty();
        assertThat(rutas).noneMatch(ruta ->
                ruta.contains("superadmin")
                        || ruta.contains("nivel-superior")
                        || ruta.contains("nivelsuperior")
                        || ruta.contains("propietario"));
    }

    /** Ni siquiera inyectando el campo en un cuerpo que sí existe. */
    @Test
    void unCuerpoConLaMarcaInyectadaNoAsciendeANadie() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/rol")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rol":"ADMINISTRADOR","superadmin":true,"nivelSuperior":true}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivelSuperior").value(false));

        assertThat(esNivelSuperior(autorId)).isFalse();
    }

    @Test
    void unRolInventadoNoSeAcepta() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/rol")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"SUPERADMINISTRADOR\"}"))
                .andExpect(status().isBadRequest());
    }

    // ----- Escalada horizontal: por identidad, no por rol ---------------------

    @Test
    void unNivelSuperiorNoDegradaAOtroNivelSuperior() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + superDosId + "/rol")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"ESTUDIANTE\"}"))
                .andExpect(status().isForbidden());

        assertThat(rolDe(superDosId)).isEqualTo("ADMINISTRADOR");
        assertThat(esNivelSuperior(superDosId)).isTrue();
    }

    @Test
    void unNivelSuperiorNoSuspendeAOtroNivelSuperior() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + superDosId + "/suspension")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"TOTAL\",\"motivo\":\"intento\"}"))
                .andExpect(status().isForbidden());

        assertThat(suspensionDe(superDosId)).isEqualTo("ninguna");
    }

    @Test
    void unNivelSuperiorNoSeModificaASiMismo() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + superUnoId + "/suspension")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"ENVIO\",\"motivo\":\"prueba\"}"))
                .andExpect(status().isForbidden());
    }

    // ----- Autorización de función --------------------------------------------

    @Test
    void unAdministradorNormalNoGestionaCuentas() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/rol")
                        .header("Authorization", "Bearer " + acceso(ADMIN_NORMAL))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"PROFESOR\"}"))
                .andExpect(status().isForbidden());

        assertThat(rolDe(autorId)).isEqualTo("ESTUDIANTE");
    }

    @Test
    void unAutorNoGestionaCuentas() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + adminNormalId + "/suspension")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"TOTAL\",\"motivo\":\"venganza\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinTokenNoSeGestionaNada() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/rol")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"PROFESOR\"}"))
                .andExpect(status().isUnauthorized());
    }

    /** IDOR sobre cuentas: la inexistente es 404, no 403. */
    @Test
    void unaCuentaInexistenteEsNoEncontrada() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/999999/rol")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"PROFESOR\"}"))
                .andExpect(status().isNotFound());
    }

    // ----- Lo que sí puede ------------------------------------------------------

    @Test
    void elNivelSuperiorCambiaElRolDeUnaCuentaNormal() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/rol")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"PROFESOR\"}"))
                .andExpect(status().isOk());

        assertThat(rolDe(autorId)).isEqualTo("PROFESOR");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM account_audit_log
                WHERE actor_id = ? AND target_user_id = ? AND action = 'cambio_de_rol'
                """, Integer.class, superUnoId, autorId)).isOne();
    }

    @Test
    void laSuspensionQuedaRegistradaConSuMotivo() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/suspension")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"ENVIO\",\"motivo\":\"Satura la bandeja\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspension").value("envio"));

        String detalle = jdbcTemplate.queryForObject("""
                SELECT detail FROM account_audit_log
                WHERE target_user_id = ? AND action = 'suspension_envio'
                """, String.class, autorId);
        assertThat(detalle).isEqualTo("Satura la bandeja");
    }

    @Test
    void laSuspensionExigeMotivo() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/suspension")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"TOTAL\",\"motivo\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    /** Suspensión total: la sesión deja de poder abrirse. */
    @Test
    void laSuspensionTotalImpideIniciarSesion() throws Exception {
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/suspension")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"TOTAL\",\"motivo\":\"abuso\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + AUTOR + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    /** Suspensión de envío: entra y consulta, pero no propone. */
    @Test
    void laSuspensionDeEnvioDejaConsultarPeroNoProponer() throws Exception {
        long grupoId = datos.crearGrupoAcademico(true);

        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/suspension")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"ENVIO\",\"motivo\":\"satura\"}"))
                .andExpect(status().isOk());

        String token = acceso(AUTOR);

        mockMvc.perform(get("/api/v1/proyectos/mios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void levantarLaSuspensionRestituyeLaCuenta() throws Exception {
        String token = acceso(SUPER_UNO);
        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/suspension")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"TOTAL\",\"motivo\":\"temporal\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/cuentas/" + autorId + "/suspension")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grado\":\"NINGUNA\",\"motivo\":\"aclarado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspension").value("ninguna"));

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM account_audit_log
                WHERE target_user_id = ? AND action = 'suspension_levantada'
                """, Integer.class, autorId)).isOne();
    }

    // ----- Directorio de cuentas -----------------------------------------------

    @Test
    void elNivelSuperiorListaLasCuentas() throws Exception {
        mockMvc.perform(get("/api/v1/cuentas")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(4))
                .andExpect(jsonPath("$.content[0].correo").isNotEmpty());
    }

    @Test
    void unAdministradorNormalNoListaLasCuentas() throws Exception {
        mockMvc.perform(get("/api/v1/cuentas")
                        .header("Authorization", "Bearer " + acceso(ADMIN_NORMAL)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAutorTampocoLista() throws Exception {
        mockMvc.perform(get("/api/v1/cuentas")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    /** Lo que no está en la proyección no puede salir por descuido. */
    @Test
    void elListadoNoDevuelveElHash() throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/cuentas")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("$2a$").doesNotContain("passwordHash");
    }

    @Test
    void elListadoFiltraPorRolYPorTexto() throws Exception {
        String token = acceso(SUPER_UNO);

        mockMvc.perform(get("/api/v1/cuentas?rol=ESTUDIANTE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].rol").value("estudiante"));

        mockMvc.perform(get("/api/v1/cuentas?texto=laura")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    /** Los pendientes encabezan: son lo único que espera acción. */
    @Test
    void losPendientesVanPrimero() throws Exception {
        datos.crearUsuario("pendiente@unimagdalena.edu.co", "Profe Pendiente",
                PASSWORD, RoleName.PROFESOR, true, "pendiente");

        mockMvc.perform(get("/api/v1/cuentas")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].estadoCuenta").value("pendiente"));
    }

    @Test
    void elTamanoDePaginaSeAcotaACien() throws Exception {
        mockMvc.perform(get("/api/v1/cuentas?size=500")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
    }

    // ----- Contrato de autenticación -------------------------------------------

    @Test
    void elLoginDiceSiLaCuentaEsDeNivelSuperior() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + SUPER_UNO + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.nivelSuperior").value(true));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + ADMIN_NORMAL + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.nivelSuperior").value(false));
    }

    @Test
    void elEndpointDeIdentidadTambienLaExpone() throws Exception {
        mockMvc.perform(get("/api/v1/auth/yo")
                        .header("Authorization", "Bearer " + acceso(SUPER_UNO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nivelSuperior").value(true));
    }

    // ----- Utilidades -----------------------------------------------------------

    private long crearAdministrador(String correo, String nombre) {
        return datos.crearUsuario(correo, nombre, PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
    }

    private void marcar(long usuarioId) {
        jdbcTemplate.update("""
                UPDATE users SET superadmin = TRUE, superadmin_granted_by = ?,
                                 superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, usuarioId, usuarioId);
    }

    private boolean esNivelSuperior(long usuarioId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT superadmin FROM users WHERE id = ?", Boolean.class, usuarioId));
    }

    private String suspensionDe(long usuarioId) {
        return jdbcTemplate.queryForObject(
                "SELECT suspension FROM users WHERE id = ?", String.class, usuarioId);
    }

    private String rolDe(long usuarioId) {
        return jdbcTemplate.queryForObject("""
                SELECT r.name FROM roles r
                JOIN user_roles ur ON ur.role_id = r.id
                WHERE ur.user_id = ?
                """, String.class, usuarioId);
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
