package com.ideario.banco.catalog.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

class CatalogoApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private int categoriasActivasIniciales;

    /**
     * Los catálogos son datos semilla de V2 y {@code limpiar()} no los toca —los
     * proyectos los referencian—, así que una prueba que renombre o desactive
     * dejaría sucia a la siguiente. Aquí se restituye el estado sembrado.
     */
    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        jdbcTemplate.update("DELETE FROM categories WHERE slug NOT IN "
                + "('ing','salud','sociales','agro','edu','ambiente')");
        jdbcTemplate.update("DELETE FROM project_types WHERE name = 'Prototipo funcional'");
        jdbcTemplate.update("UPDATE categories SET active = TRUE");
        jdbcTemplate.update("UPDATE project_types SET active = TRUE");
        jdbcTemplate.update(
                "UPDATE categories SET name = 'Ingeniería y Tecnología' WHERE slug = 'ing'");

        datos.crearUsuario(ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        categoriasActivasIniciales = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM categories WHERE active", Integer.class);
    }

    // ----- Consulta -----------------------------------------------------------

    @Test
    void unAutorConsultaLosCatalogos() throws Exception {
        String token = acceso(AUTOR);

        mockMvc.perform(get("/api/v1/catalogos/categorias")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(categoriasActivasIniciales))
                .andExpect(jsonPath("$.content[0].clave").isNotEmpty());

        mockMvc.perform(get("/api/v1/catalogos/tipos-proyecto")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void sinTokenNoSeConsulta() throws Exception {
        mockMvc.perform(get("/api/v1/catalogos/categorias")).andExpect(status().isUnauthorized());
    }

    /** La clave es la identidad estable con la que el frontend colorea. */
    @Test
    void laCategoriaExponeSuClave() throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/catalogos/categorias?size=100")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).contains("\"clave\":\"ing\"");
    }

    @Test
    void losInactivosSonExclusivosDelAdministrador() throws Exception {
        mockMvc.perform(get("/api/v1/catalogos/categorias?incluirInactivos=true")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/catalogos/categorias?incluirInactivos=true")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void elTamanoDePaginaSeAcotaACien() throws Exception {
        mockMvc.perform(get("/api/v1/catalogos/categorias?size=500")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(100));
    }

    // ----- Administración -----------------------------------------------------

    @Test
    void elAdministradorCreaCategoriaYTipo() throws Exception {
        String token = acceso(ADMIN);

        mockMvc.perform(post("/api/v1/catalogos/categorias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Cultura y Patrimonio\",\"clave\":\"cultura\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clave").value("cultura"))
                .andExpect(jsonPath("$.activa").value(true));

        mockMvc.perform(post("/api/v1/catalogos/tipos-proyecto")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Prototipo funcional\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void unAutorNoAdministraCatalogos() throws Exception {
        String token = acceso(AUTOR);

        mockMvc.perform(post("/api/v1/catalogos/categorias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Pirata\",\"clave\":\"pirata\"}"))
                .andExpect(status().isForbidden());

        Long id = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = 'ing'", Long.class);

        mockMvc.perform(patch("/api/v1/catalogos/categorias/" + id + "/estado")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activa\":false}"))
                .andExpect(status().isForbidden());
    }

    /** RN-007: desactivar no borra la fila ni desengancha los proyectos. */
    @Test
    void desactivarNoBorraNiAfectaALosProyectos() throws Exception {
        Long categoriaId = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = 'ing'", Long.class);
        long autorId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?", Long.class, AUTOR);
        long proyectoId = datos.crearProyecto("PRY-2026-9001", "Proyecto clasificado", autorId, "borrador");

        mockMvc.perform(patch("/api/v1/catalogos/categorias/" + categoriaId + "/estado")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activa\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activa").value(false));

        Integer filas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM categories WHERE id = ?", Integer.class, categoriaId);
        Long categoriaDelProyecto = jdbcTemplate.queryForObject(
                "SELECT category_id FROM projects WHERE id = ?", Long.class, proyectoId);

        assertThat(filas).isOne();
        assertThat(categoriaDelProyecto).isEqualTo(categoriaId);

        // Y deja de ofrecerse para proyectos nuevos.
        mockMvc.perform(get("/api/v1/catalogos/categorias?size=100")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(jsonPath("$.content.length()").value(categoriasActivasIniciales - 1));
    }

    @Test
    void renombrarNoCambiaLaClave() throws Exception {
        Long categoriaId = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = 'ing'", Long.class);

        mockMvc.perform(patch("/api/v1/catalogos/categorias/" + categoriaId)
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ingeniería, Tecnología e Innovación\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ingeniería, Tecnología e Innovación"))
                .andExpect(jsonPath("$.clave").value("ing"));
    }

    @Test
    void unaClaveDuplicadaSeRechaza() throws Exception {
        mockMvc.perform(post("/api/v1/catalogos/categorias")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Otra ingeniería\",\"clave\":\"ing\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unaClaveConFormatoInvalidoSeRechaza() throws Exception {
        mockMvc.perform(post("/api/v1/catalogos/categorias")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Con mayúsculas\",\"clave\":\"NO Valida\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unaCategoriaInexistenteEsNoEncontrada() throws Exception {
        mockMvc.perform(patch("/api/v1/catalogos/categorias/999999")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"No existe\"}"))
                .andExpect(status().isNotFound());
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
