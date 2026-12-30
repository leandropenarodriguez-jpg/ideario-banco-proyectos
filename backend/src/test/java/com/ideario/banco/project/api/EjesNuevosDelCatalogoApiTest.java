package com.ideario.banco.project.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.time.Duration;
import java.time.Instant;
import java.sql.Timestamp;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * Los tres ejes que el catálogo no sabía recortar y ahora sí.
 *
 * <p>Estaban declarados y apagados en la barra de filtros, con el motivo a la
 * vista, porque {@code GET /proyectos} no los aceptaba. Estas pruebas son lo que
 * impide que vuelvan a apagarse sin que nadie se entere.
 */
class EjesNuevosDelCatalogoApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "administrador.corriente@ideario.test";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(ADMIN, "Admin", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    @DisplayName("El tipo de proyecto recorta y además viaja resuelto en la fila")
    void recortaPorTipoYLoDevuelve() throws Exception {
        long investigacion = datos.crearProyecto("PRY-2026-8001", "De investigación", autorId, "enviado");
        datos.crearProyecto("PRY-2026-8002", "De innovación", autorId, "enviado");
        cambiarTipo("PRY-2026-8002", "innovación");

        String token = acceso(ADMIN);

        // Sin recorte salen los dos, y el tipo llega con nombre: sin eso la
        // pantalla podía filtrar por tipo pero no enseñar cuál era.
        mockMvc.perform(get("/api/v1/proyectos").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[*].tipo").exists());

        mockMvc.perform(get("/api/v1/proyectos")
                        .param("tipoId", String.valueOf(idDeTipo("investigación")))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-2026-8001"))
                .andExpect(jsonPath("$.content[0].tipo").value("investigación"))
                .andExpect(jsonPath("$.content[0].tipoId").value(investigacion > 0 ? idDeTipo("investigación") : null));
    }

    /**
     * El envío no es una columna de {@code projects}: consta en el historial. Se
     * usa el PRIMER envío, que es lo que significa «recibido».
     */
    @Test
    @DisplayName("La fecha de envío recorta por el primer envío del proyecto")
    void recortaPorFechaDeEnvio() throws Exception {
        datos.crearProyecto("PRY-2026-8010", "Viejo", autorId, "enviado", 90);
        datos.crearProyecto("PRY-2026-8011", "Reciente", autorId, "enviado", 2);

        String desde = Instant.now().minus(Duration.ofDays(30)).toString();
        String token = acceso(ADMIN);

        mockMvc.perform(get("/api/v1/proyectos")
                        .param("enviadoDesde", desde)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-2026-8011"));
    }

    @Test
    @DisplayName("La fecha de publicación recorta por la última publicación")
    void recortaPorFechaDePublicacion() throws Exception {
        long publicado = datos.crearProyecto("PRY-2026-8020", "Publicado", autorId, "publicado");
        datos.crearProyecto("PRY-2026-8021", "Solo enviado", autorId, "enviado");
        publicarHace(publicado, 3);

        String desde = Instant.now().minus(Duration.ofDays(30)).toString();
        String token = acceso(ADMIN);

        mockMvc.perform(get("/api/v1/proyectos")
                        .param("publicadoDesde", desde)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-2026-8020"));
    }

    /**
     * Los ODS se suman con O y no con Y: quien pide «3 y 4» busca lo que toque
     * salud o educación, no lo que toque las dos cosas.
     */
    @Test
    @DisplayName("Los ODS se suman con O, y solo cuenta la declaración vigente")
    void recortaPorOdsSumandoConO() throws Exception {
        long conSalud = datos.crearProyecto("PRY-2026-8030", "Salud", autorId, "enviado");
        long conEducacion = datos.crearProyecto("PRY-2026-8031", "Educación", autorId, "enviado");
        datos.crearProyecto("PRY-2026-8032", "Sin ODS", autorId, "enviado");
        declararOds(conSalud, 3);
        declararOds(conEducacion, 4);

        String token = acceso(ADMIN);

        mockMvc.perform(get("/api/v1/proyectos")
                        .param("ods", "3").param("ods", "4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));

        mockMvc.perform(get("/api/v1/proyectos")
                        .param("ods", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value("PRY-2026-8030"));
    }

    /**
     * Un número que no es un objetivo no se ignora en silencio: ignorarlo
     * devolvería resultados como si el filtro no existiera, y quien lo mandó
     * creería que su recorte se aplicó.
     */
    @Test
    @DisplayName("Un ODS fuera del catálogo responde 400, no se ignora")
    void odsInvalidoEsPeticionMalFormada() throws Exception {
        String token = acceso(ADMIN);

        mockMvc.perform(get("/api/v1/proyectos")
                        .param("ods", "42")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    // ----- utilidades de escenario --------------------------------------------

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }

    private long idDeTipo(String nombre) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM project_types WHERE name = ?", Long.class, nombre);
    }

    private void cambiarTipo(String codigo, String nombreDelTipo) {
        jdbcTemplate.update(
                "UPDATE projects SET project_type_id = (SELECT id FROM project_types WHERE name = ?)"
                        + " WHERE code = ?", nombreDelTipo, codigo);
    }

    private void publicarHace(long proyectoId, int dias) {
        Instant cuando = Instant.now().minus(Duration.ofDays(dias));
        jdbcTemplate.update("""
                INSERT INTO project_status_history (project_id, changed_by, previous_status,
                                                    new_status, created_at, updated_at)
                VALUES (?, ?, 'aprobado', 'publicado', ?, ?)
                """, proyectoId, autorId, Timestamp.from(cuando), Timestamp.from(cuando));
    }

    /** Declaración vigente con una contribución al objetivo indicado. */
    private void declararOds(long proyectoId, int numero) {
        Long declaracion = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_declarations (project_id, version, declared_by, created_at)
                VALUES (?, 1, ?, CURRENT_TIMESTAMP)
                RETURNING id
                """, Long.class, proyectoId, autorId);
        jdbcTemplate.update("""
                INSERT INTO project_sdg_contributions
                    (declaration_id, sdg_number, contribution, primary_contribution, created_at)
                VALUES (?, ?, 'Contribuye de forma directa', TRUE, CURRENT_TIMESTAMP)
                """, declaracion, numero);
    }
}
