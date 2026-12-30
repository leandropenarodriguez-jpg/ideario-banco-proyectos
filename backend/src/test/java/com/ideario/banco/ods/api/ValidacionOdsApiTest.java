package com.ideario.banco.ods.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.review.service.ValidacionService;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class ValidacionOdsApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ValidacionService validacionService;

    private long adminId;
    private long autorId;
    private long proyectoId;
    private Declaracion declaracion;

    @BeforeEach
    void prepararDatos() throws Exception {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        proyectoId = datos.crearProyecto(
                "PRY-2026-0001", "Proyecto para validar ODS", autorId, "borrador");
        declaracion = declarar();
        jdbcTemplate.update("UPDATE projects SET status = 'en_revision' WHERE id = ?", proyectoId);
    }

    @Test
    void aprobarExigeUnaValidacionCompletaDeLaVersionVigente() throws Exception {
        decidir("{\"decision\":\"aprobado\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("validar la declaración ODS")));
        assertThat(estado()).isEqualTo("en_revision");
        assertThat(contar("SELECT COUNT(*) FROM project_reviews WHERE project_id = ?", proyectoId))
                .isZero();

        decidir(decision("aprobado", null, List.of(
                resultado(declaracion.contribuciones().getFirst(), "validada", null))))
                .andExpect(status().isUnprocessableEntity());
        decidir(decision("aprobado", null, List.of(
                resultado(declaracion.contribuciones().getFirst(), "validada", null),
                resultado(declaracion.contribuciones().get(1), "objetada", "No corresponde"))))
                .andExpect(status().isUnprocessableEntity());

        decidir(decision("aprobado", null, todosValidados()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("aprobado"));

        mockMvc.perform(get(rutaOds())
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoValidacion").value("validada"))
                .andExpect(jsonPath("$.validadaPorId").value(String.valueOf(adminId)))
                .andExpect(jsonPath("$.validadaPor").value("Adriana Castro"))
                .andExpect(jsonPath("$.validadaEl").isNotEmpty())
                .andExpect(jsonPath("$.via").value("revision"))
                .andExpect(jsonPath("$.contribuciones[0].estadoValidacion").value("validada"))
                .andExpect(jsonPath("$.contribuciones[1].estadoValidacion").value("validada"));
        assertThat(contar("""
                SELECT COUNT(*) FROM project_sdg_validation_results resultado
                JOIN project_sdg_validation_events evento
                  ON evento.id = resultado.validation_event_id
                WHERE evento.declaration_id = ? AND resultado.result = 'validada'
                """, declaracion.id())).isEqualTo(2);
    }

    @Test
    void devolverPermiteObjetarSoloParteYDejaLaDeclaracionEditable() throws Exception {
        decidir(decision("devuelto", "Precisa la contribución declarada", List.of(
                resultado(declaracion.contribuciones().getFirst(), "objetada",
                        "La explicación no demuestra el aporte."))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("devuelto"));

        mockMvc.perform(get(rutaOds())
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiereDeclaracion").value(false))
                .andExpect(jsonPath("$.estadoValidacion").value("objetada"))
                .andExpect(jsonPath("$.via").value("revision"))
                .andExpect(jsonPath("$.contribuciones[0].estadoValidacion").value("objetada"))
                .andExpect(jsonPath("$.contribuciones[0].observacion")
                        .value("La explicación no demuestra el aporte."))
                .andExpect(jsonPath("$.contribuciones[1].estadoValidacion").value("sin_validar"));

        reemplazarDeclaracion(1).andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.estadoValidacion").value("sin_validar"));
    }

    @Test
    void objetarExigeObservacionYNoAceptaIdsDeOtraDeclaracion() throws Exception {
        decidir(decision("devuelto", "Debe corregirse", List.of(
                resultado(declaracion.contribuciones().getFirst(), "objetada", null))))
                .andExpect(status().isUnprocessableEntity());
        decidir(decision("devuelto", "Debe corregirse", List.of(
                new Resultado(999999L, "objetada", "No pertenece"))))
                .andExpect(status().isConflict());

        assertThat(estado()).isEqualTo("en_revision");
        assertThat(contar(
                "SELECT COUNT(*) FROM project_sdg_validation_events WHERE declaration_id = ?",
                declaracion.id())).isZero();
    }

    @Test
    void unaDeclaracionYaValidadaSePublicaSinDuplicarElEvento() throws Exception {
        decidir(decision("aprobado", null, todosValidados())).andExpect(status().isOk());
        datos.otorgarConsentimiento(proyectoId, autorId);

        publicar(null).andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("publicado"));

        assertThat(contar(
                "SELECT COUNT(*) FROM project_sdg_validation_events WHERE declaration_id = ?",
                declaracion.id())).isOne();
    }

    @Test
    void unaRevisionRedundanteEnPublicacionSeRechazaSinIgnorarElCuerpo() throws Exception {
        decidir(decision("aprobado", null, todosValidados())).andExpect(status().isOk());
        datos.otorgarConsentimiento(proyectoId, autorId);

        publicar(revision(todosValidados()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("ya fue validada")));

        assertThat(estado()).isEqualTo("aprobado");
        assertThat(contar(
                "SELECT COUNT(*) FROM project_sdg_validation_events WHERE declaration_id = ?",
                declaracion.id())).isOne();
    }

    @Test
    void unaAprobacionAutomaticaExigeValidacionHumanaAlPublicar() throws Exception {
        long analisisId = crearAnalisis();
        validacionService.decidirAutomaticamente(
                proyectoId, adminId, analisisId, true, null);
        datos.otorgarConsentimiento(proyectoId, autorId);

        publicar(null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("validar la declaración ODS")));
        publicar(revision(todosValidados()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("publicado"));

        mockMvc.perform(get(rutaOds())
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoValidacion").value("validada"))
                .andExpect(jsonPath("$.validadaPorId").value(String.valueOf(adminId)))
                .andExpect(jsonPath("$.via").value("publicacion"));
    }

    @Test
    void unaValidacionDeAprobacionRevertidaNoAutorizaOtraAprobacionAutomatica()
            throws Exception {
        decidir(decision("aprobado", null, todosValidados())).andExpect(status().isOk());
        marcarComoNivelSuperior();
        validacionService.revertirDecision(
                proyectoId, adminId, "La aprobación requiere un nuevo examen");
        validacionService.decidirAutomaticamente(
                proyectoId, adminId, crearAnalisis(), true, null);
        datos.otorgarConsentimiento(proyectoId, autorId);

        mockMvc.perform(get(rutaOds())
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoValidacion").value("sin_validar"))
                .andExpect(jsonPath("$.validadaPorId")
                        .value(org.hamcrest.Matchers.nullValue()));
        publicar(null).andExpect(status().isUnprocessableEntity());
        publicar(revision(todosValidados()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("publicado"));

        assertThat(contar(
                "SELECT COUNT(*) FROM project_sdg_validation_events WHERE declaration_id = ?",
                declaracion.id())).isEqualTo(2);
    }

    private Declaracion declarar() throws Exception {
        String respuesta = mockMvc.perform(put(rutaOds())
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"versionEsperada":null,"contribuciones":[
                                  {"numeroOds":4,"principal":true,
                                   "contribucion":"Mejora oportunidades educativas."},
                                  {"numeroOds":10,"principal":false,
                                   "contribucion":"Reduce barreras de acceso."}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(respuesta);
        return new Declaracion(
                json.get("declaracionId").asLong(),
                List.of(
                        json.get("contribuciones").get(0).get("id").asLong(),
                        json.get("contribuciones").get(1).get("id").asLong()));
    }

    private org.springframework.test.web.servlet.ResultActions reemplazarDeclaracion(int version)
            throws Exception {
        return mockMvc.perform(put(rutaOds())
                .header("Authorization", "Bearer " + acceso(AUTOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"versionEsperada":%d,"contribuciones":[
                          {"numeroOds":4,"principal":true,
                           "contribucion":"Precisa el resultado educativo verificable."}
                        ]}
                        """.formatted(version)));
    }

    private org.springframework.test.web.servlet.ResultActions decidir(String cuerpo)
            throws Exception {
        return mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                .header("Authorization", "Bearer " + acceso(ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private org.springframework.test.web.servlet.ResultActions publicar(String revision)
            throws Exception {
        var peticion = post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                .header("Authorization", "Bearer " + acceso(ADMIN));
        if (revision != null) {
            peticion.contentType(MediaType.APPLICATION_JSON).content(revision);
        }
        return mockMvc.perform(peticion);
    }

    private String decision(String decision, String observacion, List<Resultado> resultados)
            throws Exception {
        var raiz = objectMapper.createObjectNode();
        raiz.put("decision", decision);
        if (observacion != null) {
            raiz.put("observacion", observacion);
        }
        raiz.set("revisionOds", objectMapper.readTree(revision(resultados)).get("revisionOds"));
        return objectMapper.writeValueAsString(raiz);
    }

    private String revision(List<Resultado> resultados) throws Exception {
        var raiz = objectMapper.createObjectNode();
        var revision = raiz.putObject("revisionOds");
        revision.put("declaracionId", String.valueOf(declaracion.id()));
        var filas = revision.putArray("resultados");
        for (Resultado resultado : resultados) {
            var fila = filas.addObject();
            fila.put("contribucionId", String.valueOf(resultado.contribucionId()));
            fila.put("resultado", resultado.resultado());
            if (resultado.observacion() != null) {
                fila.put("observacion", resultado.observacion());
            }
        }
        return objectMapper.writeValueAsString(raiz);
    }

    private List<Resultado> todosValidados() {
        return declaracion.contribuciones().stream()
                .map(id -> resultado(id, "validada", null))
                .toList();
    }

    private static Resultado resultado(long id, String resultado, String observacion) {
        return new Resultado(id, resultado, observacion);
    }

    private long crearAnalisis() {
        Long id = jdbcTemplate.queryForObject("""
                INSERT INTO project_analyses (
                    project_id, status, result_json, created_at, updated_at)
                VALUES (?, 'completado', '{}'::jsonb, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, proyectoId);
        if (id == null) {
            throw new IllegalStateException("No se creó el análisis de prueba");
        }
        return id;
    }

    private void marcarComoNivelSuperior() {
        jdbcTemplate.update("""
                UPDATE users
                SET superadmin = TRUE,
                    superadmin_granted_by = id,
                    superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, adminId);
    }

    private String estado() {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId);
    }

    private int contar(String sql, Object... argumentos) {
        Integer total = jdbcTemplate.queryForObject(sql, Integer.class, argumentos);
        return total == null ? 0 : total;
    }

    private String rutaOds() {
        return "/api/v1/proyectos/" + proyectoId + "/ods";
    }

    private String acceso(String correo) throws Exception {
        String respuesta = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\""
                                + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(respuesta).get("accessToken").asText();
    }

    private record Declaracion(long id, List<Long> contribuciones) {
    }

    private record Resultado(long contribucionId, String resultado, String observacion) {
    }
}
