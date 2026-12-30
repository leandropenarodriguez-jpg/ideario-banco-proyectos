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
 * Bloque 1.F: revertir una decisión ya tomada por otro administrador.
 *
 * <p>Es la operación delicada del bloque: un proyecto firme vuelve a la bandeja.
 */
class ReversionApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String SUPER = "super@ideario.co";
    private static final String ADMIN = "admin@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long superId;
    private long adminId;
    private long autorId;
    private long proyectoId;

    @BeforeEach
    void prepararDatos() throws Exception {
        datos.limpiar();
        superId = datos.crearUsuario(SUPER, "Super", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        adminId = datos.crearUsuario(ADMIN, "Admin", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        marcar(superId);

        proyectoId = datos.crearProyecto("PRY-2026-7001", "Proyecto decidido", autorId, "enviado");
        // El administrador normal aprueba: esa es la decisión que se revertirá.
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\",\"observacion\":\"Cumple\"}"))
                .andExpect(status().isOk());
    }

    // ----- Quién puede ---------------------------------------------------------

    @Test
    void unAdministradorNormalNoPuedeRevertir() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/reversion")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Me arrepentí\"}"))
                .andExpect(status().isForbidden());

        assertThat(estadoDe(proyectoId)).isEqualTo("aprobado");
    }

    @Test
    void unAutorTampoco() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/reversion")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"quiero seguir editando\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinTokenTampoco() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/reversion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"anonimo\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ----- La reversión --------------------------------------------------------

    @Test
    void laReversionYLaDevolucionConservanLosOdsComoOpcionales() throws Exception {
        assertThat(jdbcTemplate.queryForObject("""
                SELECT sdg_declaration_required FROM projects WHERE id = ?
                """, Boolean.class, proyectoId)).isFalse();

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/reversion")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"La ficha no acreditaba el presupuesto\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("en_revision"));

        assertThat(estadoDe(proyectoId)).isEqualTo("en_revision");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT sdg_declaration_required FROM projects WHERE id = ?
                """, Boolean.class, proyectoId)).isFalse();

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"devuelto",
                                 "observacion":"Debe completar la declaración ODS"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("devuelto"));

        assertThat(jdbcTemplate.queryForObject("""
                SELECT sdg_declaration_required FROM projects WHERE id = ?
                """, Boolean.class, proyectoId)).isFalse();
    }

    /**
     * El punto que pedía el bloque: una reversión no puede parecer una decisión
     * normal en la auditoría, y debe decir de quién era lo deshecho.
     */
    @Test
    void laReversionEsDistinguibleEnElHistorialYDiceDeQuienEraLaDecision() throws Exception {
        revertir("La ficha no acreditaba el presupuesto");

        Map<String, Object> fila = jdbcTemplate.queryForMap("""
                SELECT changed_by, previous_status, new_status,
                       reverted_decision_by, reversion_reason
                FROM project_status_history
                WHERE project_id = ? AND reverted_decision_by IS NOT NULL
                """, proyectoId);

        assertThat(fila.get("changed_by")).isEqualTo(superId);
        assertThat(fila.get("reverted_decision_by")).isEqualTo(adminId);
        assertThat(fila.get("previous_status")).isEqualTo("aprobado");
        assertThat(fila.get("new_status")).isEqualTo("en_revision");
        assertThat(fila.get("reversion_reason")).isEqualTo("La ficha no acreditaba el presupuesto");

        // Y ninguna de las filas normales se confunde con ella.
        Integer normales = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_status_history
                WHERE project_id = ? AND reverted_decision_by IS NULL
                """, Integer.class, proyectoId);
        assertThat(normales).isPositive();
    }

    /**
     * El historial que devuelve la API tiene que decir quién revirtió y por qué.
     * Sin esos dos campos, la interfaz no puede distinguir una reversión de una
     * decisión normal en la línea de tiempo, que es exactamente lo que el bloque
     * 1.F prohíbe. Estaban en la respuesta desde el 9-ago pero sin prueba.
     */
    @Test
    void elHistorialDevuelveQuienRevirtioYElMotivo() throws Exception {
        revertir("La ficha no acreditaba el presupuesto");

        String cuerpo = mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/historial")
                        .header("Authorization", "Bearer " + acceso(SUPER)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode reversion = StreamSupport
                .stream(objectMapper.readTree(cuerpo).spliterator(), false)
                .filter(paso -> !paso.path("revertidaPor").isNull())
                .findFirst()
                .orElseThrow(() -> new AssertionError("El historial no marca la reversión"));

        assertThat(reversion.path("revertidaPor").asText()).isEqualTo("Admin");
        assertThat(reversion.path("motivoReversion").asText())
                .isEqualTo("La ficha no acreditaba el presupuesto");
        assertThat(reversion.path("estadoNuevo").asText()).isEqualTo("en_revision");

        // Y un movimiento normal no puede parecerse a una reversión.
        boolean hayNormalesSinMarca = StreamSupport
                .stream(objectMapper.readTree(cuerpo).spliterator(), false)
                .anyMatch(paso -> paso.path("revertidaPor").isNull());
        assertThat(hayNormalesSinMarca).isTrue();
    }

    @Test
    void elMotivoQuedaComoObservacionParaElAutor() throws Exception {
        revertir("Falta el aval del comité");

        String contenido = jdbcTemplate.queryForObject("""
                SELECT content FROM project_observations
                WHERE project_id = ? ORDER BY id DESC LIMIT 1
                """, String.class, proyectoId);
        assertThat(contenido).contains("Falta el aval del comité");
    }

    @Test
    void revertirExigeMotivoEscrito() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/reversion")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"   \"}"))
                .andExpect(status().isBadRequest());

        assertThat(estadoDe(proyectoId)).isEqualTo("aprobado");
    }

    /** También se revierte un rechazo, que es el caso que más le importa al autor. */
    @Test
    void unRechazoTambienSeRevierte() throws Exception {
        long rechazado = datos.crearProyecto("PRY-2026-7002", "Otro", autorId, "enviado");
        mockMvc.perform(post("/api/v1/proyectos/" + rechazado + "/decision")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"rechazado\",\"observacion\":\"No cumple\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/proyectos/" + rechazado + "/reversion")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"El rechazo fue por un error de lectura\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("en_revision"));
    }

    /** La máquina de estados no se esquiva: sin decisión no hay nada que revertir. */
    @Test
    void unBorradorNoTieneDecisionQueRevertir() throws Exception {
        long borrador = datos.crearProyecto("PRY-2026-7003", "Sin decidir", autorId, "borrador");

        mockMvc.perform(post("/api/v1/proyectos/" + borrador + "/reversion")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"intento\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void unProyectoInexistenteEsNoEncontrado() throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/999999/reversion")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"intento\"}"))
                .andExpect(status().isNotFound());
    }

    // ----- Utilidades ----------------------------------------------------------

    private void revertir(String motivo) throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/reversion")
                        .header("Authorization", "Bearer " + acceso(SUPER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"" + motivo + "\"}"))
                .andExpect(status().isOk());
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
