package com.ideario.banco.review.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

/** Observaciones e historial: evidencia del proceso, inmutable (RN-008). */
class ObservacionesApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        datos.crearUsuario(OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    // ----- Alta --------------------------------------------------------------

    @Test
    void elAdministradorPuedeObservarSinDecidir() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "En estudio", autorId, "en_revision");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Revisar las referencias del capítulo 3\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contenido").value("Revisar las referencias del capítulo 3"))
                .andExpect(jsonPath("$.autor").value("Adriana Castro"));

        assertThat(estadoDe(proyectoId)).isEqualTo("en_revision");
    }

    @Test
    void unAutorNoPuedeObservar() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Ya lo corregí\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unaObservacionVaciaSeRechaza() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "En estudio", autorId, "en_revision");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    // ----- Lectura -----------------------------------------------------------

    @Test
    void elDuenoVeLasObservacionesDeSuProyecto() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Devuelto", autorId, "enviado");
        observar(proyectoId, "Falta la metodología");

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].contenido").value("Falta la metodología"));
    }

    /**
     * La explicación de una devolución vive en observaciones, no en el historial
     * de estados. Se fija el recorrido completo para que el autor no reciba solo
     * el rótulo «devuelto» sin saber qué debe corregir.
     */
    @Test
    void elAutorRecibeComoObservacionElMotivoDeLaDevolucion() throws Exception {
        long proyectoId = datos.crearProyecto(
                "PRY-2026-0010", "Proyecto a corregir", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decision":"devuelto",
                                 "observacion":"Precisa la muestra y justifica el tamaño elegido"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("devuelto"));

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].contenido")
                        .value("Precisa la muestra y justifica el tamaño elegido"))
                .andExpect(jsonPath("$[0].autor").value("Adriana Castro"));

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unTerceroNoVeLasObservacionesAjenas() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Ajeno", autorId, "enviado");
        observar(proyectoId, "Falta la metodología");

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    @Test
    void lasObservacionesLleganEnOrdenDeCreacion() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con historia", autorId, "en_revision");
        observar(proyectoId, "Primera");
        observar(proyectoId, "Segunda");

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].contenido").value("Primera"))
                .andExpect(jsonPath("$[1].contenido").value("Segunda"));
    }

    @Test
    void unaObservacionNoSePuedeBorrar() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con historia", autorId, "en_revision");
        observar(proyectoId, "Queda constancia");

        mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isMethodNotAllowed());
    }

    // ----- Historial ---------------------------------------------------------

    @Test
    void elHistorialLlegaEnOrdenConSuAutor() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con historia", autorId, "enviado");

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/historial")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].estadoNuevo").value("borrador"))
                .andExpect(jsonPath("$[1].estadoNuevo").value("enviado"))
                .andExpect(jsonPath("$[1].estadoAnterior").value("borrador"))
                .andExpect(jsonPath("$[1].autor").value("Laura Meza"));
    }

    @Test
    void unTerceroNoVeElHistorialAjeno() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Ajeno", autorId, "enviado");

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/historial")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    // ----- Notificación cableada --------------------------------------------

    @Test
    void unaDecisionRegistraLaNotificacionComoPendiente() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "A devolver", autorId, "enviado");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"devuelto\",\"observacion\":\"Falta metodología\"}"))
                .andExpect(status().isOk());

        assertThat(contar("SELECT COUNT(*) FROM notifications WHERE project_id = ? "
                + "AND recipient_email = ? AND status = 'pendiente' AND type = 'devuelto'",
                proyectoId, AUTOR)).isOne();
    }

    // ----- Utilidades --------------------------------------------------------

    private void observar(long proyectoId, String contenido) throws Exception {
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"" + contenido + "\"}"))
                .andExpect(status().isCreated());
    }

    private String estadoDe(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId);
    }

    private int contar(String consulta, Object... argumentos) {
        Integer total = jdbcTemplate.queryForObject(consulta, Integer.class, argumentos);
        return total == null ? 0 : total;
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
