package com.ideario.banco.taxonomy.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

class ConsultaDeTaxonomiaApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String ESTUDIANTE = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long universidadActivaId;
    private long facultadActivaId;
    private long asignaturaActivaId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        datos.crearUsuario(ESTUDIANTE, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        sembrarTaxonomiaConInactivos();
    }

    /**
     * Una universidad activa (con una facultad activa y otra inactiva, una
     * asignatura con un grupo activo y otro inactivo) y una universidad
     * inactiva completa.
     */
    private void sembrarTaxonomiaConInactivos() {
        Long municipioId = jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = '47001'", Long.class);

        universidadActivaId = jdbcTemplate.queryForObject("""
                INSERT INTO universities (municipality_id, name, acronym, active)
                VALUES (?, 'Universidad del Magdalena', 'UNIMAGDALENA', TRUE) RETURNING id
                """, Long.class, municipioId);
        jdbcTemplate.update("""
                INSERT INTO universities (municipality_id, name, acronym, active)
                VALUES (?, 'Universidad del Atlántico', 'UNIATLANTICO', FALSE)
                """, municipioId);

        facultadActivaId = jdbcTemplate.queryForObject("""
                INSERT INTO faculties (university_id, name, code, active)
                VALUES (?, 'Facultad de Ingeniería', 'ING', TRUE) RETURNING id
                """, Long.class, universidadActivaId);
        jdbcTemplate.update("""
                INSERT INTO faculties (university_id, name, code, active)
                VALUES (?, 'Facultad de Humanidades', 'HUM', FALSE)
                """, universidadActivaId);

        asignaturaActivaId = jdbcTemplate.queryForObject("""
                INSERT INTO subjects (faculty_id, name, code, active)
                VALUES (?, 'Proyecto de Grado I', 'ING-401', TRUE) RETURNING id
                """, Long.class, facultadActivaId);

        jdbcTemplate.update("""
                INSERT INTO academic_groups (subject_id, name, code, term, active)
                VALUES (?, 'Grupo 1', 'G1', '2026-1', TRUE), (?, 'Grupo 2', 'G2', '2026-1', FALSE)
                """, asignaturaActivaId, asignaturaActivaId);
    }

    @Test
    void lasUniversidadesSePaginanYExcluyenInactivasPorDefecto() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomia/universidades")
                        .header("Authorization", "Bearer " + acceso(ESTUDIANTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].sigla").value("UNIMAGDALENA"))
                .andExpect(jsonPath("$.content[0].id").isString())
                .andExpect(jsonPath("$.content[0].activa").value(true))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void sinTokenLaConsultaRespondeNoAutorizado() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomia/universidades"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/taxonomia/arbol"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void incluirInactivosEsExclusivoDelAdministrador() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomia/universidades?incluirInactivos=true")
                        .header("Authorization", "Bearer " + acceso(ESTUDIANTE)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/taxonomia/universidades?incluirInactivos=true")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    void losNivelesAnidadosFiltranPorPadreYRespondenNoEncontradoSiElPadreNoExiste() throws Exception {
        String token = acceso(ESTUDIANTE);

        mockMvc.perform(get("/api/v1/taxonomia/universidades/" + universidadActivaId + "/facultades")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("ING"));

        mockMvc.perform(get("/api/v1/taxonomia/facultades/" + facultadActivaId + "/asignaturas")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("ING-401"));

        mockMvc.perform(get("/api/v1/taxonomia/asignaturas/" + asignaturaActivaId + "/grupos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("G1"))
                .andExpect(jsonPath("$.content[0].periodo").value("2026-1"));

        mockMvc.perform(get("/api/v1/taxonomia/universidades/999999/facultades")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void elAdministradorVeLosGruposInactivosCuandoLosPide() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomia/asignaturas/" + asignaturaActivaId
                        + "/grupos?incluirInactivos=true")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    /** RNF §6.3: `size` mayor al tope se rebaja, nunca se sirve tal cual. */
    @Test
    void elTamanoDePaginaSeAcotaAlMaximo() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomia/universidades?size=500")
                        .header("Authorization", "Bearer " + acceso(ESTUDIANTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
    }

    @Test
    void elArbolLlegaAnidadoYSoloConActivosPorDefecto() throws Exception {
        mockMvc.perform(get("/api/v1/taxonomia/arbol")
                        .header("Authorization", "Bearer " + acceso(ESTUDIANTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.universidades.length()").value(1))
                .andExpect(jsonPath("$.universidades[0].sigla").value("UNIMAGDALENA"))
                .andExpect(jsonPath("$.universidades[0].facultades.length()").value(1))
                .andExpect(jsonPath("$.universidades[0].facultades[0].asignaturas.length()").value(1))
                .andExpect(jsonPath(
                        "$.universidades[0].facultades[0].asignaturas[0].grupos.length()").value(1))
                .andExpect(jsonPath(
                        "$.universidades[0].facultades[0].asignaturas[0].grupos[0].codigo").value("G1"));

        // Orden por nombre: el Atlántico (inactivo y sin facultades) va primero.
        mockMvc.perform(get("/api/v1/taxonomia/arbol?incluirInactivos=true")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.universidades.length()").value(2))
                .andExpect(jsonPath("$.universidades[0].sigla").value("UNIATLANTICO"))
                .andExpect(jsonPath("$.universidades[0].activa").value(false))
                .andExpect(jsonPath("$.universidades[1].facultades.length()").value(2));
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
