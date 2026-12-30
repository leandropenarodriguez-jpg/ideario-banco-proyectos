package com.ideario.banco.quality.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.service.MotorDeAnalisis;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class RevisionDeterministaApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "autor.revision@ideario.test";
    private static final String OTRO = "otro.revision@ideario.test";
    private static final String ADMIN = "admin.revision@ideario.test";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MotorDeAnalisis motor;

    private long autorId;
    private long otroId;
    private long proyectoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                AUTOR, "Autor de revisión", PASSWORD,
                RoleName.ESTUDIANTE, true, "aprobada");
        otroId = datos.crearUsuario(
                OTRO, "Otro autor", PASSWORD,
                RoleName.PROFESOR, true, "aprobada");
        datos.crearUsuario(
                ADMIN, "Administradora", PASSWORD,
                RoleName.ADMINISTRADOR, true, "aprobada");
        proyectoId = datos.crearProyecto(
                "PRY-2026-0800", "Sistema comunitario para medir el agua",
                autorId, "borrador");
    }

    @Test
    void lasCincoCorrenConElMotorApagadoYNoGuardanElResultado() throws Exception {
        long publicado = datos.crearProyecto(
                "PRY-2026-0801", "Sistema comunitario para medir agua costera",
                otroId, "publicado");
        datos.otorgarConsentimiento(publicado, otroId);

        assertThat(motor.estaDisponible()).isFalse();
        Integer analisisAntes = totalDe("project_analyses");
        Integer proyectosAntes = totalDe("projects");

        mockMvc.perform(get("/api/v1/proyectos/{id}/revision", proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proyectoId").value(String.valueOf(proyectoId)))
                .andExpect(jsonPath("$.capacidades.length()").value(5))
                .andExpect(jsonPath("$.capacidades[*].capacidad").value(org.hamcrest.Matchers
                        .contains(
                                "completitud_ficha",
                                "cadena_de_valor",
                                "indicadores_medibles",
                                "coherencia_territorial",
                                "posible_duplicado")))
                .andExpect(jsonPath("$.capacidades[?(@.capacidad=='cadena_de_valor')]"
                        + ".hallazgos.length()").value(1))
                .andExpect(jsonPath("$.capacidades[?(@.capacidad=='posible_duplicado')]"
                        + ".hallazgos[0].enlace").value("/repositorio/PRY-2026-0801"))
                .andExpect(jsonPath("$.capacidades[?(@.capacidad=='posible_duplicado')]"
                        + ".hallazgos[0].porcentajeParecido")
                        .value(org.hamcrest.Matchers.contains(80)));

        assertThat(totalDe("project_analyses")).isEqualTo(analisisAntes);
        assertThat(totalDe("projects")).isEqualTo(proyectosAntes);
    }

    @Test
    void elProyectoAjenoEsCuatrocientosCuatroYNoFiltraSusDatos() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/{id}/revision", proyectoId)
                        .header("Authorization", "Bearer " + acceso(OTRO)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAnonimoNoPuedeRevisar() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/{id}/revision", proyectoId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unAdministradorPuedeEjecutarLasCincoComprobaciones() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/{id}/revision", proyectoId)
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacidades.length()").value(5));
    }

    @Test
    void elLocalizadorDeCadenaCoincideConElIndiceQueRecibeElCliente() throws Exception {
        String token = acceso(AUTOR);
        String cadena = """
                {
                  "causas":[{"descripcion":"Baja cobertura"}],
                  "objetivos":[{"descripcion":"Ampliar cobertura","indiceDeLaCausa":0}],
                  "productos":[{"nombre":"Servicio ampliado","indiceDelObjetivo":0}],
                  "actividades":[{"nombre":"Adecuar sede","indiceDelProducto":0}]
                }
                """;

        mockMvc.perform(put("/api/v1/proyectos/{id}/cadena-de-valor", proyectoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cadena))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[0].nombre").value("Servicio ampliado"));

        mockMvc.perform(get("/api/v1/proyectos/{id}/revision", proyectoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.capacidades[?(@.capacidad=='cadena_de_valor')]"
                                + ".hallazgos[0].elemento.tipo")
                        .value(org.hamcrest.Matchers.contains("producto")))
                .andExpect(jsonPath(
                        "$.capacidades[?(@.capacidad=='cadena_de_valor')]"
                                + ".hallazgos[0].elemento.identificador")
                        .value(org.hamcrest.Matchers.contains("0")));
    }

    private Integer totalDe(String tabla) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tabla, Integer.class);
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\""
                                + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }
}
