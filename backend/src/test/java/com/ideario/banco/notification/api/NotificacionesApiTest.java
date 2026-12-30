package com.ideario.banco.notification.api;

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

/**
 * Notificaciones dentro del sistema (bloque 2.C).
 *
 * <p>Lo que se comprueba aquí no es que lleguen, sino que <em>no</em> lleguen a
 * quien no le tocan: una notificación ajena es una fuga.
 */
class NotificacionesApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long autorId;
    private long otroAutorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        otroAutorId = datos.crearUsuario(
                OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    // ----- Aislamiento entre destinatarios ----------------------------------

    @Test
    void cadaCuentaSoloVeLasSuyas() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        notificar(autorId, "proyecto_devuelto", proyectoId);
        notificar(otroAutorId, "proyecto_aprobado", proyectoId);

        mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].tipo").value("proyecto_devuelto"));

        mockMvc.perform(get("/api/v1/notificaciones")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].tipo").value("proyecto_aprobado"));
    }

    @Test
    void marcarLeidaUnaNotificacionAjenaEsCuatrocientosCuatro() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        long ajena = notificar(otroAutorId, "proyecto_aprobado", proyectoId);

        mockMvc.perform(post("/api/v1/notificaciones/" + ajena + "/lectura")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNotFound());

        // Y sigue sin leer para su dueño.
        assertThat(contar("SELECT COUNT(*) FROM user_notifications WHERE id = ? AND read_at IS NULL",
                ajena)).isOne();
    }

    @Test
    void eliminarUnaNotificacionPropiaLaQuitaYActualizaElConteo() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        long propia = notificar(autorId, "proyecto_devuelto", proyectoId);
        notificar(autorId, "observacion_nueva", proyectoId);

        mockMvc.perform(delete("/api/v1/notificaciones/" + propia)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/notificaciones")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.noLeidas").value(1));
    }

    @Test
    void eliminarTodasSoloQuitaLasPropias() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        notificar(autorId, "proyecto_devuelto", proyectoId);
        notificar(autorId, "observacion_nueva", proyectoId);
        notificar(otroAutorId, "proyecto_aprobado", proyectoId);

        mockMvc.perform(delete("/api/v1/notificaciones")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/notificaciones")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.noLeidas").value(0));

        assertThat(contar("SELECT COUNT(*) FROM user_notifications WHERE recipient_id = ?", otroAutorId))
                .isOne();
    }
    @Test
    void eliminarUnaNotificacionAjenaEsCuatrocientosCuatro() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        long ajena = notificar(otroAutorId, "proyecto_aprobado", proyectoId);

        mockMvc.perform(delete("/api/v1/notificaciones/" + ajena)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNotFound());

        assertThat(contar("SELECT COUNT(*) FROM user_notifications WHERE id = ?", ajena))
                .isOne();
    }

    @Test
    void unAnonimoNoLee() throws Exception {
        mockMvc.perform(get("/api/v1/notificaciones")).andExpect(status().isUnauthorized());
    }

    // ----- Lectura -----------------------------------------------------------

    @Test
    void elConteoDeNoLeidasCoincideConLaLista() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        notificar(autorId, "proyecto_devuelto", proyectoId);
        notificar(autorId, "observacion_nueva", proyectoId);
        long leida = notificar(autorId, "proyecto_aprobado", proyectoId);
        jdbcTemplate.update("UPDATE user_notifications SET read_at = now() WHERE id = ?", leida);

        mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.noLeidas").value(2));
    }

    @Test
    void sinNotificacionesElConteoEsCero() throws Exception {
        mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.noLeidas").value(0));
    }

    @Test
    void marcarUnaComoLeidaBajaElConteo() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        long propia = notificar(autorId, "proyecto_devuelto", proyectoId);
        notificar(autorId, "observacion_nueva", proyectoId);

        mockMvc.perform(post("/api/v1/notificaciones/" + propia + "/lectura")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(jsonPath("$.noLeidas").value(1));
    }

    @Test
    void marcarTodasNoTocaLasDeOtros() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        notificar(autorId, "proyecto_devuelto", proyectoId);
        notificar(autorId, "observacion_nueva", proyectoId);
        notificar(otroAutorId, "proyecto_aprobado", proyectoId);

        mockMvc.perform(post("/api/v1/notificaciones/lectura")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNoContent());

        assertThat(contar("SELECT COUNT(*) FROM user_notifications "
                + "WHERE recipient_id = ? AND read_at IS NULL", autorId)).isZero();
        assertThat(contar("SELECT COUNT(*) FROM user_notifications "
                + "WHERE recipient_id = ? AND read_at IS NULL", otroAutorId)).isOne();
    }

    @Test
    void lasMasRecientesVanPrimero() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "enviado");
        long antigua = notificar(autorId, "proyecto_devuelto", proyectoId);
        jdbcTemplate.update(
                "UPDATE user_notifications SET created_at = now() - interval '5 days' WHERE id = ?",
                antigua);
        notificar(autorId, "proyecto_aprobado", proyectoId);

        mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(jsonPath("$.content[0].tipo").value("proyecto_aprobado"))
                .andExpect(jsonPath("$.content[1].tipo").value("proyecto_devuelto"));
    }

    @Test
    void elTamanoDePaginaSeAcota() throws Exception {
        mockMvc.perform(get("/api/v1/notificaciones")
                        .param("size", "5000")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(50));
    }

    @Test
    void laNotificacionLlevaAlProyectoQueLaOrigino() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Con código", autorId, "enviado");
        notificar(autorId, "proyecto_devuelto", proyectoId);

        mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(jsonPath("$.content[0].proyectoId").value(String.valueOf(proyectoId)))
                .andExpect(jsonPath("$.content[0].codigoProyecto").value("PRY-2026-0001"))
                .andExpect(jsonPath("$.content[0].tituloProyecto").value("Con código"));
    }

    // ----- Utilidades --------------------------------------------------------

    private long notificar(long destinatarioId, String tipo, long proyectoId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO user_notifications (recipient_id, type, project_id)
                VALUES (?, ?, ?) RETURNING id
                """, Long.class, destinatarioId, tipo, proyectoId);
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
