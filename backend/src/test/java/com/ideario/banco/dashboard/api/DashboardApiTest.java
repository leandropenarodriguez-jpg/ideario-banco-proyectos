package com.ideario.banco.dashboard.api;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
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

class DashboardApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String ESTUDIANTE = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        long autorId = datos.crearUsuario(
                ESTUDIANTE, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");

        datos.crearProyecto("PRY-2026-0001", "Monitoreo de la Ciénaga Grande", autorId, "publicado");
        datos.crearProyecto("PRY-2026-0002", "Alerta temprana por inundación", autorId, "enviado");
        datos.crearProyecto("PRY-2026-0003", "Riego inteligente para mango", autorId, "borrador");
    }

    @Test
    void sinTokenRespondeNoAutorizado() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resumen"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void conRolQueNoEsAdministradorRespondeProhibido() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resumen")
                        .header("Authorization", "Bearer " + acceso(ESTUDIANTE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void conAdministradorDevuelveElResumen() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resumen")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores.length()").value(4))
                .andExpect(jsonPath("$.indicadores[0].etiqueta").value("Proyectos totales"))
                .andExpect(jsonPath("$.indicadores[0].valor").value(3))
                .andExpect(jsonPath("$.indicadores[1].etiqueta").value("Pendientes de revisión"))
                .andExpect(jsonPath("$.indicadores[2].etiqueta").value("Aprobados"))
                .andExpect(jsonPath("$.indicadores[3].etiqueta").value("Usuarios registrados"))
                .andExpect(jsonPath("$.enviosPorMes.length()").value(12));
    }

    /** El orden dibuja la barra de flujo del panel: es contrato, no presentación libre. */
    @Test
    void porEstadoTraeLosOchoEstadosEnOrdenDeCicloDeVida() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resumen")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porEstado.length()").value(8))
                .andExpect(jsonPath("$.porEstado[0].clave").value("borrador"))
                .andExpect(jsonPath("$.porEstado[1].clave").value("enviado"))
                .andExpect(jsonPath("$.porEstado[2].clave").value("en_revision"))
                .andExpect(jsonPath("$.porEstado[3].clave").value("devuelto"))
                .andExpect(jsonPath("$.porEstado[4].clave").value("aprobado"))
                .andExpect(jsonPath("$.porEstado[5].clave").value("publicado"))
                .andExpect(jsonPath("$.porEstado[6].clave").value("rechazado"))
                .andExpect(jsonPath("$.porEstado[7].clave").value("archivado"))
                .andExpect(jsonPath("$.porEstado[2].etiqueta").value("En revisión"))
                .andExpect(jsonPath("$.porEstado[0].valor").value(1))
                .andExpect(jsonPath("$.porEstado[3].valor").value(0));
    }

    /** Un bigint mayor que 2^53 pierde precisión en JavaScript. */
    @Test
    void todoIdentificadorSeSerializaComoTexto() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resumen")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proyectosRecientes[0].id").isString())
                .andExpect(jsonPath("$.proyectosRecientes[0].autor.id").isString())
                .andExpect(jsonPath("$.actividadReciente[0].id").isString())
                .andExpect(jsonPath("$.porEstado[0].valor").isNumber())
                .andExpect(jsonPath("$.indicadores[0].valor").isNumber());
    }

    @Test
    void elResumenNoExponeCorreosNiEstadoDeCuentaDeTerceros() throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/dashboard/resumen")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(cuerpo)
                .doesNotContain(ESTUDIANTE, "@unimagdalena.edu.co", "$2a$", "accountStatus");
    }

    @Test
    void losProyectosRecientesTraenUbicacionYAutorPublicable() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resumen")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proyectosRecientes[0].ubicacion.departamento").value("Magdalena"))
                .andExpect(jsonPath("$.proyectosRecientes[0].ubicacion.municipio").value("Santa Marta"))
                .andExpect(jsonPath("$.proyectosRecientes[0].autor.tipoAutor").value("estudiante"))
                .andExpect(jsonPath("$.proyectosRecientes[0].autor.nombre").value("Laura Meza"))
                .andExpect(jsonPath("$.proyectosRecientes[0].publicadoEl").isNotEmpty());
    }

    /**
     * La lista promete «últimos publicados», así que no puede traer nada más.
     * Antes no filtraba por estado y colaba borradores que su autor no había
     * enviado, con la fecha de creación presentada como si fuera de recepción.
     */
    @Test
    void losProyectosRecientesSoloTraenPublicados() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/resumen")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proyectosRecientes[*].estado")
                        .value(everyItem(equalTo("publicado"))))
                .andExpect(jsonPath("$.proyectosRecientes[*].recibidoEl").doesNotExist());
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
