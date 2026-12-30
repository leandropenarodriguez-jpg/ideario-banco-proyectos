package com.ideario.banco.project.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * RN-012: tope de propuestas simultáneas esperando decisión.
 *
 * <p>Es una medida de seguridad: sin ella una cuenta comprometida inunda la
 * bandeja del administrador y deja la validación inoperante.
 */
class LimiteDePropuestasApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProyectoService proyectoService;

    private long autorId;
    private long otroAutorId;
    private long grupoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        otroAutorId = datos.crearUsuario(
                OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
    }

    @Test
    void elCuartoEnvioSimultaneoSeRechaza() throws Exception {
        dejarPendientes(autorId, 3);
        long cuarto = prepararEnviable(autorId);

        mockMvc.perform(post("/api/v1/proyectos/" + cuarto + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("máximo de 3")));

        assertThat(estadoDe(cuarto)).isEqualTo("borrador");
    }

    @Test
    void conDosPendientesElTerceroSiPasa() throws Exception {
        dejarPendientes(autorId, 2);
        long tercero = prepararEnviable(autorId);

        mockMvc.perform(post("/api/v1/proyectos/" + tercero + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("enviado"));
    }

    /** Un devuelto no cuenta: la pelota la tiene el autor, no el administrador. */
    @Test
    void losDevueltosNoConsumenCupo() throws Exception {
        dejarPendientes(autorId, 2);
        long devuelto = prepararEnviable(autorId);
        jdbcTemplate.update("UPDATE projects SET status = 'devuelto' WHERE id = ?", devuelto);
        long cuarto = prepararEnviable(autorId);

        mockMvc.perform(post("/api/v1/proyectos/" + cuarto + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk());
    }

    /** Ni los aprobados, rechazados o archivados: ya se decidieron. */
    @Test
    void losProyectosYaDecididosNoConsumenCupo() throws Exception {
        dejarPendientes(autorId, 3);
        jdbcTemplate.update("UPDATE projects SET status = 'aprobado' WHERE owner_id = ? "
                + "AND status = 'enviado'", autorId);
        long siguiente = prepararEnviable(autorId);

        mockMvc.perform(post("/api/v1/proyectos/" + siguiente + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk());
    }

    @Test
    void elTopeEsPorAutorYNoGlobal() throws Exception {
        dejarPendientes(autorId, 3);
        long delOtro = prepararEnviable(otroAutorId);

        mockMvc.perform(post("/api/v1/proyectos/" + delOtro + "/envio")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isOk());
    }

    /** El tope se mira antes que la ficha: no se manda a corregir a quien no podrá enviar. */
    @Test
    void elTopeSeAvisaAntesQueLosCamposFaltantes() throws Exception {
        dejarPendientes(autorId, 3);
        long vacio = proyectoService.crearBorrador(autorId, grupoId).getId();

        mockMvc.perform(post("/api/v1/proyectos/" + vacio + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors.length()").value(0))
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("esperando decisión")));
    }

    @Test
    void elMensajeExplicaLasSalidas() throws Exception {
        dejarPendientes(autorId, 3);
        long cuarto = prepararEnviable(autorId);

        String cuerpo = mockMvc.perform(post("/api/v1/proyectos/" + cuarto + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity())
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).contains("Espera").contains("devuelto").contains("archiven");
    }

    // ----- Utilidades ---------------------------------------------------------

    /** Deja `cuantos` proyectos del autor en estado `enviado`. */
    private void dejarPendientes(long propietarioId, int cuantos) {
        for (int i = 0; i < cuantos; i++) {
            long id = proyectoService.crearBorrador(propietarioId, grupoId).getId();
            jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", id);
        }
    }

    /** Borrador con la ficha mínima completa, listo para enviarse. */
    private long prepararEnviable(long propietarioId) throws Exception {
        long id = proyectoService.crearBorrador(propietarioId, grupoId).getId();
        String correo = propietarioId == autorId ? AUTOR : OTRO_AUTOR;

        Long categoriaId = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = 'ing'", Long.class);
        Long tipoId = jdbcTemplate.queryForObject(
                "SELECT id FROM project_types LIMIT 1", Long.class);

        mockMvc.perform(put("/api/v1/proyectos/" + id)
                        .header("Authorization", "Bearer " + acceso(correo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Propuesta %d","categoriaId":"%d","tipoId":"%d",
                                 "resumen":"Resumen suficiente para la ficha mínima.",
                                 "planteamientoProblema":"El problema está descrito aquí.",
                                 "objetivoGeneral":"Caracterizar la situación.",
                                 "objetivosEspecificos":["Levantar información primaria"],
                                 "metodologia":"Muestreo por estaciones fijas.",
                                 "palabrasClave":["agua"],"autorizaPublicacion":true,
                                 "actualizadoEl":"%s"}
                """.formatted(id, categoriaId, tipoId, versionDe(id, correo))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/proyectos/" + id + "/ods")
                        .header("Authorization", "Bearer " + acceso(correo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"versionEsperada":null,"contribuciones":[
                                  {"numeroOds":9,"principal":true,
                                   "contribucion":"Desarrolla una solución aplicable al territorio."}
                                ]}
                                """))
                .andExpect(status().isOk());

        jdbcTemplate.update("""
                INSERT INTO attachments (project_id, uploaded_by, original_name, stored_name,
                                         content_type, size, is_public, created_at, updated_at)
                VALUES (?, ?, 'documento-principal.pdf', ?, 'application/pdf', 2048, FALSE, ?, ?)
                """, id, propietarioId, UUID.randomUUID().toString(),
                Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        return id;
    }

    private String estadoDe(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId);
    }

    /**
     * La versión vigente, leída con un GET previo. Guardar exige declarar qué
     * versión se leyó, así que el recorrido de la prueba es el mismo que el de
     * un cliente real: leer y después escribir.
     */
    private String versionDe(long proyectoId, String correo) throws Exception {
        return objectMapper.readTree(mockMvc.perform(
                        get("/api/v1/proyectos/" + proyectoId)
                                .header("Authorization", "Bearer " + acceso(correo)))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString())
                .get("actualizadoEl").asText();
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
