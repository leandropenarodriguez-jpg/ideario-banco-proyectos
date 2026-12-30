package com.ideario.banco.ods.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class DeclaracionOdsApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO = "diego.pertuz@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long autorId;
    private long proyectoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        datos.crearUsuario(
                OTRO, "Diego Pertuz", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        proyectoId = datos.crearProyecto(
                "PRY-2026-0001", "Proyecto con ODS", autorId, "borrador");
    }

    @Test
    void elCatalogoPublicoTieneLosDiecisieteObjetivosOficiales() throws Exception {
        mockMvc.perform(get("/api/v1/ods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(17))
                .andExpect(jsonPath("$[0].numero").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Fin de la pobreza"))
                .andExpect(jsonPath("$[0].color").value("#E5243B"))
                .andExpect(jsonPath("$[0].colorHex").doesNotExist())
                .andExpect(jsonPath("$[16].numero").value(17));
    }

    @Test
    void sinDeclaracionNoInventaVersionNiIdentificadores() throws Exception {
        mockMvc.perform(get(ruta())
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.declaracionId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.requiereDeclaracion").value(false))
                .andExpect(jsonPath("$.declaradaPorId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.estadoValidacion").value("sin_declaracion"))
                .andExpect(jsonPath("$.contribuciones").isEmpty());
    }

    @Test
    void creaUnaVersionHumanaConAuditoriaEIdsComoString() throws Exception {
        String respuesta = reemplazar(AUTOR, null, contribucionesIniciales())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.declaracionId").isString())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.declaradaPorId").value(String.valueOf(autorId)))
                .andExpect(jsonPath("$.declaradaEl").isNotEmpty())
                .andExpect(jsonPath("$.estadoValidacion").value("sin_validar"))
                .andExpect(jsonPath("$.contribuciones.length()").value(2))
                .andExpect(jsonPath("$.contribuciones[0].id").isString())
                .andExpect(jsonPath("$.contribuciones[0].principal").value(true))
                .andExpect(jsonPath("$.contribuciones[0].automatica").value(false))
                .andExpect(jsonPath("$.contribuciones[0].analisisId")
                        .value(org.hamcrest.Matchers.nullValue()))
                .andReturn().getResponse().getContentAsString();

        long declaracionId = objectMapper.readTree(respuesta).get("declaracionId").asLong();
        assertThat(jdbcTemplate.queryForObject("""
                SELECT declared_by FROM project_sdg_declarations WHERE id = ?
                """, Long.class, declaracionId)).isEqualTo(autorId);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_sdg_contributions
                WHERE declaration_id = ? AND NOT automated AND analysis_id IS NULL
                """, Integer.class, declaracionId)).isEqualTo(2);
    }

    @Test
    void elReemplazoVersionaSinBorrarLaEvidenciaAnterior() throws Exception {
        reemplazar(AUTOR, null, contribucionesIniciales()).andExpect(status().isOk());

        reemplazar(AUTOR, 1, """
                [{"numeroOds":4,"principal":true,
                  "contribucion":"Amplía el acceso a educación de calidad."}]
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.contribuciones.length()").value(1));

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_sdg_declarations WHERE project_id = ?
                """, Integer.class, proyectoId)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_sdg_declarations
                WHERE project_id = ? AND superseded_at IS NULL
                """, Integer.class, proyectoId)).isOne();
    }

    @Test
    void unRetryIdenticoEsIdempotentePeroUnCambioObsoletoDaConflicto() throws Exception {
        reemplazar(AUTOR, null, contribucionesIniciales()).andExpect(status().isOk());
        String segunda = """
                [{"numeroOds":4,"principal":true,
                  "contribucion":"Amplía el acceso a educación de calidad."}]
                """;
        reemplazar(AUTOR, 1, segunda)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));

        reemplazar(AUTOR, 1, segunda)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));
        reemplazar(AUTOR, 1, """
                [{"numeroOds":3,"principal":true,
                  "contribucion":"Fortalece la salud comunitaria."}]
                """)
                .andExpect(status().isConflict());

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_sdg_declarations WHERE project_id = ?
                """, Integer.class, proyectoId)).isEqualTo(2);
    }

    @Test
    void admiteTodosLosOdsSinJerarquiaPeroNoDuplicados() throws Exception {
        reemplazar(AUTOR, null, """
                [{"numeroOds":1,"principal":false,"contribucion":"Aporte uno"},
                 {"numeroOds":2,"principal":false,"contribucion":"Aporte dos"},
                 {"numeroOds":3,"principal":false,"contribucion":"Aporte tres"},
                 {"numeroOds":4,"principal":false,"contribucion":"Aporte cuatro"}]
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contribuciones.length()").value(4));

        proyectoId = datos.crearProyecto(
                "PRY-2026-0002", "Proyecto duplicado", autorId, "borrador");
        reemplazar(AUTOR, null, """
                [{"numeroOds":1,"principal":true,"contribucion":"Aporte uno"},
                 {"numeroOds":1,"principal":false,"contribucion":"Aporte repetido"}]
                """).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unaListaVaciaRetiraLaDeclaracionSinBorrarSuHistorial() throws Exception {
        reemplazar(AUTOR, null, contribucionesIniciales()).andExpect(status().isOk());

        reemplazar(AUTOR, 1, "[]")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.declaracionId").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.requiereDeclaracion").value(false))
                .andExpect(jsonPath("$.contribuciones").isEmpty());

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_sdg_declarations WHERE project_id = ?
                """, Integer.class, proyectoId)).isOne();
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM project_sdg_declarations
                WHERE project_id = ? AND superseded_at IS NULL
                """, Integer.class, proyectoId)).isZero();
    }

    @Test
    void identidadYEstadoCierranLaEdicionPorDefecto() throws Exception {
        mockMvc.perform(get(ruta())
                        .header("Authorization", "Bearer " + acceso(OTRO)))
                .andExpect(status().isNotFound());
        reemplazar(OTRO, null, contribucionesIniciales()).andExpect(status().isNotFound());

        mockMvc.perform(get(ruta())
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk());
        reemplazar(ADMIN, null, contribucionesIniciales()).andExpect(status().isNotFound());

        reemplazar(AUTOR, null, contribucionesIniciales()).andExpect(status().isOk());
        jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", proyectoId);
        reemplazar(AUTOR, 1, contribucionesIniciales()).andExpect(status().isConflict());
    }

    @Test
    void unAnonimoNoPuedeLeerNiDeclarar() throws Exception {
        mockMvc.perform(get(ruta())).andExpect(status().isUnauthorized());
        mockMvc.perform(put(ruta())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo(null, contribucionesIniciales())))
                .andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions reemplazar(
            String correo, Integer version, String contribuciones) throws Exception {
        return mockMvc.perform(put(ruta())
                .header("Authorization", "Bearer " + acceso(correo))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo(version, contribuciones)));
    }

    private String cuerpo(Integer version, String contribuciones) {
        return "{\"versionEsperada\":" + (version == null ? "null" : version)
                + ",\"contribuciones\":" + contribuciones + "}";
    }

    private static String contribucionesIniciales() {
        return """
                [{"numeroOds":4,"principal":true,
                  "contribucion":"Mejora oportunidades educativas en el territorio."},
                 {"numeroOds":10,"principal":false,
                  "contribucion":"Reduce barreras de acceso para población vulnerable."}]
                """;
    }

    private String ruta() {
        return "/api/v1/proyectos/" + proyectoId + "/ods";
    }

    private String acceso(String correo) throws Exception {
        String respuesta = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\""
                                + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(respuesta);
        return json.get("accessToken").asText();
    }
}
