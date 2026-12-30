package com.ideario.banco.export.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Exportación CSV del listado de administración (RF-025). */
class ExportacionApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long adminId;
    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    void unTituloQueEmpiezaPorIgualSaleEscapado() throws Exception {
        // Excel ejecuta como fórmula lo que empieza por = + - o @. Es una
        // vulnerabilidad, no un detalle de formato.
        datos.crearProyecto("PRY-2026-0001", "=1+1", autorId, "enviado");
        datos.crearProyecto("PRY-2026-0002", "+34 600 000 000", autorId, "enviado");
        datos.crearProyecto("PRY-2026-0003", "@dominio", autorId, "enviado");
        datos.crearProyecto("PRY-2026-0004", "-5 grados", autorId, "enviado");

        String csv = exportar();

        assertThat(csv).contains("'=1+1");
        assertThat(csv).contains("'+34 600 000 000");
        assertThat(csv).contains("'@dominio");
        assertThat(csv).contains("'-5 grados");
    }

    @Test
    void elCsvSaleEnUtf8ConMarcaDeOrdenDeBytes() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "Ingeniería y diseño", autorId, "enviado");

        byte[] bytes = respuesta(null).getResponse().getContentAsByteArray();

        assertThat(bytes[0] & 0xFF).isEqualTo(0xEF);
        assertThat(bytes[1] & 0xFF).isEqualTo(0xBB);
        assertThat(bytes[2] & 0xFF).isEqualTo(0xBF);
        assertThat(new String(bytes, StandardCharsets.UTF_8)).contains("Ingeniería y diseño");
    }

    @Test
    void elSeparadorEsPuntoYComa() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "Un proyecto", autorId, "enviado");

        String csv = exportar();

        assertThat(csv.lines().findFirst().orElseThrow()).contains(";").doesNotContain(",");
    }

    @Test
    void unaComillaEnElTextoNoRompeLaColumna() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "El \"mejor\"; proyecto", autorId, "enviado");

        String csv = exportar();

        assertThat(csv).contains("\"El \"\"mejor\"\"; proyecto\"");
    }

    @Test
    void seRespetanLosFiltrosDelListado() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "Enviado", autorId, "enviado");
        datos.crearProyecto("PRY-2026-0002", "Aprobado", autorId, "aprobado");

        String csv = respuesta("aprobado").getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(csv).contains("PRY-2026-0002").doesNotContain("PRY-2026-0001");
    }

    @Test
    void quedaConstanciaDeQuienExportoYConQueFiltros() throws Exception {
        datos.crearProyecto("PRY-2026-0001", "Un proyecto", autorId, "enviado");

        respuesta("enviado");

        Integer registros = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM export_audit_log
                 WHERE actor_id = ? AND action = 'exportacion_csv' AND detail LIKE '%enviado%'
                   AND row_count = 1
                """, Integer.class, adminId);
        assertThat(registros).isOne();
    }

    @Test
    void unAutorNoPuedeExportar() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/exportacion")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAnonimoNoPuedeExportar() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/exportacion"))
                .andExpect(status().isUnauthorized());
    }

    private String exportar() throws Exception {
        return respuesta(null).getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /**
     * El cuerpo se escribe en streaming, así que la petición arranca asíncrona:
     * sin despachar el async, MockMvc solo devuelve lo escrito antes de ceder el
     * hilo —la marca de orden de bytes y nada más—.
     */
    private MvcResult respuesta(String estado) throws Exception {
        MockHttpServletRequestBuilder peticion = get("/api/v1/proyectos/exportacion")
                .header("Authorization", "Bearer " + acceso(ADMIN));
        if (estado != null) {
            peticion = peticion.param("estado", estado);
        }
        MvcResult inicial = mockMvc.perform(peticion)
                .andExpect(request().asyncStarted())
                .andReturn();
        return mockMvc.perform(asyncDispatch(inicial))
                .andExpect(status().isOk())
                .andReturn();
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
