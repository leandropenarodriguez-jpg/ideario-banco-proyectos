package com.ideario.banco.taxonomy.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class EdicionDeTaxonomiaApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String ESTUDIANTE = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long universidadId;
    private long facultadId;
    private long asignaturaId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        datos.crearUsuario(ESTUDIANTE, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");

        Long municipioId = jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = '47001'", Long.class);
        universidadId = jdbcTemplate.queryForObject("""
                INSERT INTO universities (municipality_id, name, acronym, active)
                VALUES (?, 'Universidad del Magdalena', 'UNIMAGDALENA', TRUE) RETURNING id
                """, Long.class, municipioId);
        facultadId = jdbcTemplate.queryForObject("""
                INSERT INTO faculties (university_id, name, code, active)
                VALUES (?, 'Facultad de Ingeniería', 'ING', TRUE) RETURNING id
                """, Long.class, universidadId);
        asignaturaId = jdbcTemplate.queryForObject("""
                INSERT INTO subjects (faculty_id, name, code, active)
                VALUES (?, 'Proyecto de Grado I', 'ING-401', TRUE) RETURNING id
                """, Long.class, facultadId);
    }

    @Test
    void elAdministradorCreaLosCuatroNiveles() throws Exception {
        String token = acceso(ADMIN);

        mockMvc.perform(post("/api/v1/taxonomia/universidades")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Universidad de La Guajira","sigla":"UNIGUAJIRA",
                                 "codigoMunicipioDane":"44001"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"));

        mockMvc.perform(post("/api/v1/taxonomia/universidades/" + universidadId + "/facultades")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Facultad de Salud\",\"codigo\":\"SAL\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/taxonomia/facultades/" + facultadId + "/asignaturas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Proyecto de Grado II\",\"codigo\":\"ING-402\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/taxonomia/asignaturas/" + asignaturaId + "/grupos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Grupo 1\",\"codigo\":\"G1\",\"periodo\":\"2026-1\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void unEstudianteNoPuedeEditarLaTaxonomia() throws Exception {
        String token = acceso(ESTUDIANTE);

        mockMvc.perform(post("/api/v1/taxonomia/universidades")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Pirata","sigla":"PIRATA","codigoMunicipioDane":"47001"}"""))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/taxonomia/universidades/" + universidadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Secuestrada\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinTokenNoSePuedeEditar() throws Exception {
        mockMvc.perform(post("/api/v1/taxonomia/universidades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Anonima","sigla":"ANON","codigoMunicipioDane":"47001"}"""))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void renombrarCambiaSoloElNombre() throws Exception {
        String token = acceso(ADMIN);

        mockMvc.perform(patch("/api/v1/taxonomia/facultades/" + facultadId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Facultad de Ingeniería y Ciencias Básicas\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/taxonomia/universidades/" + universidadId + "/facultades")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.content[0].nombre")
                        .value("Facultad de Ingeniería y Ciencias Básicas"))
                .andExpect(jsonPath("$.content[0].codigo").value("ING"));
    }

    @Test
    void desactivarNoBorraLaFila() throws Exception {
        String token = acceso(ADMIN);

        mockMvc.perform(patch("/api/v1/taxonomia/facultades/" + facultadId + "/estado")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activa\":false}"))
                .andExpect(status().isNoContent());

        Integer filas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM faculties WHERE id = ?", Integer.class, facultadId);
        Boolean activa = jdbcTemplate.queryForObject(
                "SELECT active FROM faculties WHERE id = ?", Boolean.class, facultadId);
        org.assertj.core.api.Assertions.assertThat(filas).isOne();
        org.assertj.core.api.Assertions.assertThat(activa).isFalse();
    }

    @Test
    void noSePuedeColgarDeUnPadreDesactivado() throws Exception {
        String token = acceso(ADMIN);
        jdbcTemplate.update("UPDATE faculties SET active = FALSE WHERE id = ?", facultadId);

        mockMvc.perform(post("/api/v1/taxonomia/facultades/" + facultadId + "/asignaturas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Huérfana\",\"codigo\":\"HUE-1\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unCodigoDuplicadoEnElMismoPadreSeRechaza() throws Exception {
        String token = acceso(ADMIN);

        mockMvc.perform(post("/api/v1/taxonomia/universidades/" + universidadId + "/facultades")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Otra con el mismo código\",\"codigo\":\"ING\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unMunicipioInexistenteSeRechaza() throws Exception {
        mockMvc.perform(post("/api/v1/taxonomia/universidades")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Fantasma","sigla":"FANTASMA","codigoMunicipioDane":"99999"}"""))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unNodoInexistenteDevuelveNoEncontrado() throws Exception {
        mockMvc.perform(patch("/api/v1/taxonomia/facultades/999999")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"No existe\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unNivelDesconocidoEnLaRutaEsNoEncontrado() throws Exception {
        mockMvc.perform(patch("/api/v1/taxonomia/rectorados/1")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Inventado\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unNombreVacioSeRechazaConDetalleDeCampo() throws Exception {
        mockMvc.perform(post("/api/v1/taxonomia/universidades/" + universidadId + "/facultades")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"  \",\"codigo\":\"X\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(1));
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
