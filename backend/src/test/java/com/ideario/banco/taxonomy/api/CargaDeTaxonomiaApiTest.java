package com.ideario.banco.taxonomy.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class CargaDeTaxonomiaApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String ESTUDIANTE = "laura.meza@unimagdalena.edu.co";

    private static final String RUTA_SIMULACION = "/api/v1/taxonomia/cargas/simulacion";
    private static final String RUTA_APLICACION = "/api/v1/taxonomia/cargas";

    /** 2 universidades, 3 facultades, 3 asignaturas y 4 grupos. */
    private static final String CARGA_COMPLETA = """
            {
              "version": "2026-1",
              "universidades": [
                {
                  "nombre": "Universidad del Magdalena",
                  "sigla": "UNIMAGDALENA",
                  "codigoMunicipioDane": "47001",
                  "facultades": [
                    {
                      "nombre": "Facultad de Ingeniería",
                      "codigo": "ING",
                      "asignaturas": [
                        {
                          "nombre": "Proyecto de Grado I",
                          "codigo": "ING-401",
                          "grupos": [
                            { "nombre": "Grupo 1", "codigo": "G1", "periodo": "2026-1" },
                            { "nombre": "Grupo 2", "codigo": "G2", "periodo": "2026-1" }
                          ]
                        }
                      ]
                    },
                    {
                      "nombre": "Facultad de Humanidades",
                      "codigo": "HUM",
                      "asignaturas": [
                        {
                          "nombre": "Trabajo de Grado",
                          "codigo": "HUM-401",
                          "grupos": [
                            { "nombre": "Grupo 1", "codigo": "G1", "periodo": "2026-1" }
                          ]
                        }
                      ]
                    }
                  ]
                },
                {
                  "nombre": "Universidad del Atlántico",
                  "sigla": "UNIATLANTICO",
                  "codigoMunicipioDane": "08001",
                  "facultades": [
                    {
                      "nombre": "Facultad de Ingeniería",
                      "codigo": "ING",
                      "asignaturas": [
                        {
                          "nombre": "Proyecto de Grado I",
                          "codigo": "ING-401",
                          "grupos": [
                            { "nombre": "Grupo 1", "codigo": "G1", "periodo": "2026-1" }
                          ]
                        }
                      ]
                    }
                  ]
                }
              ]
            }
            """;

    /** La carga completa sin la facultad HUM: al aplicarla, HUM debe desactivarse. */
    private static final String CARGA_SIN_HUM = """
            {
              "version": "2026-2",
              "universidades": [
                {
                  "nombre": "Universidad del Magdalena",
                  "sigla": "UNIMAGDALENA",
                  "codigoMunicipioDane": "47001",
                  "facultades": [
                    {
                      "nombre": "Facultad de Ingeniería",
                      "codigo": "ING",
                      "asignaturas": [
                        {
                          "nombre": "Proyecto de Grado I",
                          "codigo": "ING-401",
                          "grupos": [
                            { "nombre": "Grupo 1", "codigo": "G1", "periodo": "2026-1" },
                            { "nombre": "Grupo 2", "codigo": "G2", "periodo": "2026-1" }
                          ]
                        }
                      ]
                    }
                  ]
                },
                {
                  "nombre": "Universidad del Atlántico",
                  "sigla": "UNIATLANTICO",
                  "codigoMunicipioDane": "08001",
                  "facultades": [
                    {
                      "nombre": "Facultad de Ingeniería",
                      "codigo": "ING",
                      "asignaturas": [
                        {
                          "nombre": "Proyecto de Grado I",
                          "codigo": "ING-401",
                          "grupos": [
                            { "nombre": "Grupo 1", "codigo": "G1", "periodo": "2026-1" }
                          ]
                        }
                      ]
                    }
                  ]
                }
              ]
            }
            """;

    @Autowired
    private ObjectMapper objectMapper;

    private long administradorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        administradorId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        datos.crearUsuario(
                ESTUDIANTE, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    void laSimulacionDevuelveElDiffSinEscribirAbsolutamenteNada() throws Exception {
        mockMvc.perform(post(RUTA_SIMULACION)
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CARGA_COMPLETA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.universidades.creaciones").value(2))
                .andExpect(jsonPath("$.facultades.creaciones").value(3))
                .andExpect(jsonPath("$.asignaturas.creaciones").value(3))
                .andExpect(jsonPath("$.grupos.creaciones").value(4))
                .andExpect(jsonPath("$.universidades.creadas[0]").value("UNIMAGDALENA"))
                .andExpect(jsonPath("$.universidades.desactivaciones").value(0));

        assertThat(contar("SELECT COUNT(*) FROM universities")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM faculties")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM subjects")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM academic_groups")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM taxonomy_imports")).isZero();
    }

    @Test
    void aplicarCreaElArbolCompletoYDejaEvidenciaDeQuienLaAplico() throws Exception {
        aplicar(CARGA_COMPLETA).andExpect(status().isOk())
                .andExpect(jsonPath("$.universidades.creaciones").value(2))
                .andExpect(jsonPath("$.grupos.creaciones").value(4));

        assertThat(contar("SELECT COUNT(*) FROM universities")).isEqualTo(2);
        assertThat(contar("SELECT COUNT(*) FROM faculties")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM subjects")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM academic_groups")).isEqualTo(4);

        Map<String, Object> evidencia = jdbcTemplate.queryForMap(
                "SELECT applied_by, version, summary::text AS resumen FROM taxonomy_imports");
        assertThat(evidencia.get("applied_by")).isEqualTo(administradorId);
        assertThat(evidencia.get("version")).isEqualTo("2026-1");
        assertThat((String) evidencia.get("resumen")).contains("UNIMAGDALENA");
    }

    @Test
    void aplicarDosVecesElMismoJsonNoDuplicaNiModificaNada() throws Exception {
        aplicar(CARGA_COMPLETA).andExpect(status().isOk());
        List<Map<String, Object>> antes = fotografiaDeLaTaxonomia();

        aplicar(CARGA_COMPLETA).andExpect(status().isOk())
                .andExpect(jsonPath("$.universidades.creaciones").value(0))
                .andExpect(jsonPath("$.universidades.actualizaciones").value(0))
                .andExpect(jsonPath("$.universidades.desactivaciones").value(0))
                .andExpect(jsonPath("$.universidades.sinCambios").value(2))
                .andExpect(jsonPath("$.facultades.sinCambios").value(3))
                .andExpect(jsonPath("$.asignaturas.sinCambios").value(3))
                .andExpect(jsonPath("$.grupos.sinCambios").value(4));

        assertThat(fotografiaDeLaTaxonomia()).isEqualTo(antes);
        // La evidencia sí registra ambas aplicaciones: es una bitácora, no estado.
        assertThat(contar("SELECT COUNT(*) FROM taxonomy_imports")).isEqualTo(2);
    }

    @Test
    void unaCargaConErroresSeRechazaCompletaConTodosLosErroresYSinEscrituraParcial() throws Exception {
        String cargaInvalida = """
                {
                  "version": "2026-1",
                  "universidades": [
                    {
                      "nombre": "Universidad del Magdalena",
                      "sigla": "UNIMAGDALENA",
                      "codigoMunicipioDane": "47001",
                      "facultades": [
                        {
                          "nombre": "Facultad de Ingeniería",
                          "codigo": "ING",
                          "asignaturas": [
                            {
                              "nombre": "Proyecto de Grado I",
                              "codigo": "ING-401",
                              "grupos": [
                                { "codigo": "G1", "periodo": "2026-1" }
                              ]
                            }
                          ]
                        },
                        {
                          "nombre": "Facultad de Ingeniería Duplicada",
                          "codigo": "ING",
                          "asignaturas": [
                            {
                              "nombre": "Trabajo de Grado",
                              "codigo": "ING-402",
                              "grupos": [
                                { "nombre": "Grupo 1", "codigo": "G1", "periodo": "2026-1" }
                              ]
                            }
                          ]
                        }
                      ]
                    }
                  ]
                }
                """;

        String respuesta = aplicar(cargaInvalida)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        assertThat(respuesta)
                .contains("universidades[0].facultades[0].asignaturas[0].grupos[0].nombre")
                .contains("universidades[0].facultades[1].codigo");

        assertThat(contar("SELECT COUNT(*) FROM universities")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM faculties")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM taxonomy_imports")).isZero();
    }

    @Test
    void loQueSaleDelJsonSeDesactivaEnCascadaYNuncaSeBorra() throws Exception {
        aplicar(CARGA_COMPLETA).andExpect(status().isOk());

        aplicar(CARGA_SIN_HUM).andExpect(status().isOk())
                .andExpect(jsonPath("$.facultades.desactivaciones").value(1))
                .andExpect(jsonPath("$.facultades.desactivadas[0]").value("UNIMAGDALENA/HUM"))
                .andExpect(jsonPath("$.asignaturas.desactivaciones").value(1))
                .andExpect(jsonPath("$.grupos.desactivaciones").value(1));

        // Sigue existiendo: desactivada, no borrada.
        assertThat(contar("SELECT COUNT(*) FROM faculties")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM faculties WHERE code = 'HUM' AND NOT active"))
                .isEqualTo(1);
        assertThat(contar("SELECT COUNT(*) FROM subjects WHERE code = 'HUM-401' AND NOT active"))
                .isEqualTo(1);
        assertThat(contar("""
                SELECT COUNT(*) FROM academic_groups grupo
                JOIN subjects asignatura ON asignatura.id = grupo.subject_id
                WHERE asignatura.code = 'HUM-401' AND NOT grupo.active
                """)).isEqualTo(1);

        // Reaparecer en el JSON reactiva el nodo: es actualización, no otra fila.
        aplicar(CARGA_COMPLETA).andExpect(status().isOk())
                .andExpect(jsonPath("$.facultades.actualizadas[0]").value("UNIMAGDALENA/HUM"));
        assertThat(contar("SELECT COUNT(*) FROM faculties")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM faculties WHERE code = 'HUM' AND active"))
                .isEqualTo(1);
    }

    @Test
    void unMunicipioDaneInexistenteRechazaLaCarga() throws Exception {
        String carga = CARGA_COMPLETA.replace("\"47001\"", "\"99999\"");

        String respuesta = aplicar(carga)
                .andExpect(status().isUnprocessableEntity())
                .andReturn().getResponse().getContentAsString();

        assertThat(respuesta)
                .contains("universidades[0].codigoMunicipioDane")
                .contains("99999");
        assertThat(contar("SELECT COUNT(*) FROM universities")).isZero();
    }

    @Test
    void losEndpointsDeCargaExigenTokenYRolDeAdministrador() throws Exception {
        mockMvc.perform(post(RUTA_SIMULACION)
                        .contentType(MediaType.APPLICATION_JSON).content(CARGA_COMPLETA))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(RUTA_APLICACION)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDeAplicacion(PASSWORD, CARGA_COMPLETA)))
                .andExpect(status().isUnauthorized());

        String tokenDeEstudiante = acceso(ESTUDIANTE);
        mockMvc.perform(post(RUTA_SIMULACION)
                        .header("Authorization", "Bearer " + tokenDeEstudiante)
                        .contentType(MediaType.APPLICATION_JSON).content(CARGA_COMPLETA))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(RUTA_APLICACION)
                        .header("Authorization", "Bearer " + tokenDeEstudiante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDeAplicacion(PASSWORD, CARGA_COMPLETA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aplicarSinReautenticacionValidaNoEscribeNada() throws Exception {
        // Contraseña equivocada: 401 y ninguna escritura.
        mockMvc.perform(post(RUTA_APLICACION)
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDeAplicacion("Contrasena.Equivocada1", CARGA_COMPLETA)))
                .andExpect(status().isUnauthorized());
        assertThat(contar("SELECT COUNT(*) FROM universities")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM taxonomy_imports")).isZero();

        // Sin contraseña: la validación del cuerpo la exige antes de procesar.
        mockMvc.perform(post(RUTA_APLICACION)
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"carga\":" + CARGA_COMPLETA + "}"))
                .andExpect(status().isBadRequest());
        assertThat(contar("SELECT COUNT(*) FROM universities")).isZero();
    }

    @Test
    void unCuerpoMayorAUnMegaSeRechazaSinProcesarlo() throws Exception {
        String cuerpoGigante = "{\"password\":\"" + PASSWORD + "\",\"carga\":{\"version\":\""
                + "x".repeat(1_100_000) + "\",\"universidades\":[]}}";

        mockMvc.perform(post(RUTA_APLICACION)
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoGigante))
                .andExpect(status().isPayloadTooLarge());
    }

    /** La contraseña jamás debe poder filtrarse por un log de la solicitud. */
    @Test
    void laSolicitudDeAplicacionNoExponeLaContrasenaEnSuToString() {
        AplicacionDeCargaRequest solicitud = new AplicacionDeCargaRequest(
                "Secreta.123", new CargaDeTaxonomia("2026-1", List.of()));

        assertThat(solicitud.toString()).doesNotContain("Secreta.123");
    }

    private org.springframework.test.web.servlet.ResultActions aplicar(String carga) throws Exception {
        return mockMvc.perform(post(RUTA_APLICACION)
                .header("Authorization", "Bearer " + acceso(ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoDeAplicacion(PASSWORD, carga)));
    }

    private static String cuerpoDeAplicacion(String password, String carga) {
        return "{\"password\":\"" + password + "\",\"carga\":" + carga + "}";
    }

    /** Estado completo de las cuatro tablas, con fechas: detecta cualquier UPDATE. */
    private List<Map<String, Object>> fotografiaDeLaTaxonomia() {
        return jdbcTemplate.queryForList("""
                SELECT 'u' AS nivel, id, name, active, updated_at FROM universities
                UNION ALL
                SELECT 'f', id, name, active, updated_at FROM faculties
                UNION ALL
                SELECT 's', id, name, active, updated_at FROM subjects
                UNION ALL
                SELECT 'g', id, name, active, updated_at FROM academic_groups
                ORDER BY nivel, id
                """);
    }

    private Integer contar(String consulta) {
        return jdbcTemplate.queryForObject(consulta, Integer.class);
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
