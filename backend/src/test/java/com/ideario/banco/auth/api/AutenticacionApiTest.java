package com.ideario.banco.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class AutenticacionApiTest extends IntegracionApiTest {

    private static final String CORREO = "adriana.castro@unimagdalena.edu.co";
    private static final String PASSWORD = "Adm1n.Ideario2026";

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void prepararCuentas() {
        datos.limpiar();
        datos.crearUsuario(CORREO, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        datos.crearUsuario("desactivada@unimagdalena.edu.co", "Cuenta Desactivada", PASSWORD,
                RoleName.ESTUDIANTE, false, "aprobada");
        datos.crearUsuario("pendiente@unicesar.edu.co", "Profesor Pendiente", PASSWORD,
                RoleName.PROFESOR, true, "pendiente");
    }

    @Test
    void unLoginCorrectoDevuelveTokenYUsuarioConIdentificadorDeTexto() throws Exception {
        mockMvc.perform(login(CORREO, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.usuario.nombre").value("Adriana Castro"))
                .andExpect(jsonPath("$.usuario.correo").value(CORREO))
                .andExpect(jsonPath("$.usuario.rol").value("administrador"))
                .andExpect(jsonPath("$.usuario.id").isString());
    }

    /**
     * RN-001 y AGENTS.md §4: los cuatro fallos deben ser indistinguibles. Se
     * comparan los cuerpos completos, no solo el código, porque un mensaje
     * distinto basta para enumerar el directorio de usuarios.
     */
    @Test
    void losCuatroFallosDeAutenticacionDevuelvenElMismo401() throws Exception {
        List<JsonNode> respuestas = List.of(
                cuerpoDe(login("no.existe@unimagdalena.edu.co", PASSWORD)),
                cuerpoDe(login(CORREO, "contrasena-incorrecta")),
                cuerpoDe(login("desactivada@unimagdalena.edu.co", PASSWORD)),
                cuerpoDe(login("pendiente@unicesar.edu.co", PASSWORD)));

        JsonNode referencia = respuestas.getFirst();
        assertThat(referencia.get("status").asInt()).isEqualTo(401);
        assertThat(referencia.get("message").asText()).isEqualTo("Correo o contraseña incorrectos");

        for (JsonNode respuesta : respuestas) {
            assertThat(respuesta.get("status")).isEqualTo(referencia.get("status"));
            assertThat(respuesta.get("error")).isEqualTo(referencia.get("error"));
            assertThat(respuesta.get("message")).isEqualTo(referencia.get("message"));
            assertThat(respuesta.get("path")).isEqualTo(referencia.get("path"));
            assertThat(respuesta.get("errors")).isEqualTo(referencia.get("errors"));
        }
    }

    @Test
    void elRefrescoRotaElTokenYElAnteriorDejaDeServir() throws Exception {
        String refrescoInicial = cuerpoDe(login(CORREO, PASSWORD)).get("refreshToken").asText();

        JsonNode rotado = cuerpoDe(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + refrescoInicial + "\"}"));
        assertThat(rotado.get("refreshToken").asText()).isNotEqualTo(refrescoInicial);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refrescoInicial + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elCierreDeSesionRevocaElRefrescoYEsIndistinguibleParaUnoInexistente() throws Exception {
        JsonNode sesion = cuerpoDe(login(CORREO, PASSWORD));
        String acceso = sesion.get("accessToken").asText();
        String refresco = sesion.get("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + acceso)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresco + "\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + acceso)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"token-que-no-existe\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresco + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void yoExigeAutenticacionYDevuelveLaIdentidadDelToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/yo")).andExpect(status().isUnauthorized());

        String acceso = cuerpoDe(login(CORREO, PASSWORD)).get("accessToken").asText();
        mockMvc.perform(get("/api/v1/auth/yo").header("Authorization", "Bearer " + acceso))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value(CORREO))
                .andExpect(jsonPath("$.rol").value("administrador"));
    }

    @Test
    void unTokenManipuladoNoAutentica() throws Exception {
        String acceso = cuerpoDe(login(CORREO, PASSWORD)).get("accessToken").asText();
        String manipulado = acceso.substring(0, acceso.lastIndexOf('.') + 1) + "firmaFalsificada";

        mockMvc.perform(get("/api/v1/auth/yo").header("Authorization", "Bearer " + manipulado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void laRespuestaDeErrorNoFiltraElHashNiElEstadoDeLaCuenta() throws Exception {
        String cuerpo = mockMvc.perform(login("pendiente@unicesar.edu.co", PASSWORD))
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("$2a$", "pendiente", "account_status", "passwordHash");
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(
            String correo, String password) {
        return post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + correo + "\",\"password\":\"" + password + "\"}");
    }

    private JsonNode cuerpoDe(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion)
            throws Exception {
        MvcResult resultado = mockMvc.perform(peticion).andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString());
    }
}
