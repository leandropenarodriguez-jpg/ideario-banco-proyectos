package com.ideario.banco.project.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Bandejas del autor: la propiedad forma parte de la consulta y no es un
 * parámetro que el cliente pueda ampliar.
 */
class BandejaDeAutorApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";
    private static final String ADMIN = "administrador.corriente@ideario.test";
    private static final String NIVEL_SUPERIOR = "propietario@ideario.test";

    @Autowired
    private ObjectMapper objectMapper;

    private long autorId;
    private long otroAutorId;
    private long grupoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        otroAutorId = datos.crearUsuario(
                OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.PROFESOR, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
    }

    @Test
    void cadaFiltroSeAplicaDentroDelDuenoYNoSobreElBanco() throws Exception {
        Escenario escenario = escenarioConFacetas();
        String token = acceso(AUTOR);

        esperarSolo("categoriaId", idDeCategoria("ing"), escenario.codigoObjetivo(), token);
        esperarSolo("entidadId", idDeEntidadDelGrupo(), escenario.codigoObjetivo(), token);
        esperarSolo("facultadId", idDeFacultadDelGrupo(), escenario.codigoObjetivo(), token);
        esperarSolo("asignaturaId", idDeAsignaturaDelGrupo(), escenario.codigoObjetivo(), token);
        esperarSolo("grupoId", grupoId, escenario.codigoObjetivo(), token);
        esperarSolo("texto", "manglar", escenario.codigoObjetivo(), token);
        esperarSolo("ano", 2026, escenario.codigoObjetivo(), token);
        esperarSolo(
                "cargadoDesde",
                Instant.now().minus(Duration.ofDays(5)),
                escenario.codigoObjetivo(),
                token);
        esperarSolo("regionId", idDeRegion("caribe"), escenario.codigoObjetivo(), token);
        esperarSolo("departamentoId", idDeDepartamento("47"), escenario.codigoObjetivo(), token);
        esperarSolo("municipioId", idDeMunicipio("47001"), escenario.codigoObjetivo(), token);
    }

    @Test
    void parametrosDeDuenoNoPuedenCambiarElAmbito() throws Exception {
        Escenario escenario = escenarioConFacetas();
        String token = acceso(AUTOR);
        String[] nombres = {
            "autorId", "ownerId", "userId", "usuarioId", "propietarioId",
            "authorId", "idAutor", "owner", "autor"
        };

        for (String nombre : nombres) {
            Set<String> codigos = codigosDe(get("/api/v1/proyectos/mios")
                    .param(nombre, String.valueOf(otroAutorId)), token);
            assertThat(codigos)
                    .as("el parámetro no documentado %s no cambia el dueño", nombre)
                    .containsExactlyInAnyOrder(
                            escenario.codigoObjetivo(), escenario.codigoControl());
        }

        MockHttpServletRequestBuilder intentoCombinado = get("/api/v1/proyectos/mios")
                .param("texto", "intrusoazul");
        for (String nombre : nombres) {
            intentoCombinado.param(nombre, String.valueOf(otroAutorId));
        }
        mockMvc.perform(intentoCombinado.header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void laRespuestaNoSerializaIdentidadRedundanteNiIdsDeLosFiltros() throws Exception {
        escenarioConFacetas();

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("texto", "manglar")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].autor").doesNotExist())
                .andExpect(jsonPath("$.content[0].autorId").doesNotExist())
                .andExpect(jsonPath("$.content[0].autorNombre").doesNotExist())
                .andExpect(jsonPath("$.content[0].autorRol").doesNotExist())
                .andExpect(jsonPath("$.content[0].categoriaId").doesNotExist())
                .andExpect(jsonPath("$.content[0].grupoId").doesNotExist())
                .andExpect(jsonPath("$.content[0].municipioId").doesNotExist());
    }

    @Test
    void borradoresContieneSoloBorradorYProyectosTodosLosDemas() throws Exception {
        for (ProjectStatus estado : ProjectStatus.values()) {
            datos.crearProyecto(
                    "PRY-2026-8" + estado.ordinal() + "00",
                    "Proyecto " + estado.valorPersistido(),
                    autorId,
                    estado.valorPersistido());
        }
        datos.crearProyecto("PRY-2026-8998", "Borrador ajeno", otroAutorId, "borrador");
        datos.crearProyecto("PRY-2026-8999", "Enviado ajeno", otroAutorId, "enviado");
        String token = acceso(AUTOR);

        assertThat(estadosDe(get("/api/v1/proyectos/mios")
                        .param("bandeja", "borradores"), token))
                .containsExactly(ProjectStatus.BORRADOR.valorPersistido());

        Set<String> esperados = new HashSet<>();
        for (ProjectStatus estado : ProjectStatus.values()) {
            if (estado != ProjectStatus.BORRADOR) {
                esperados.add(estado.valorPersistido());
            }
        }
        assertThat(estadosDe(get("/api/v1/proyectos/mios"), token))
                .containsExactlyInAnyOrderElementsOf(esperados);
        assertThat(estadosDe(get("/api/v1/proyectos/mios")
                        .param("bandeja", "proyectos"), token))
                .containsExactlyInAnyOrderElementsOf(esperados);
    }

    @Test
    void elEstadoSeIntersecaConLaBandeja() throws Exception {
        datos.crearProyecto("PRY-2026-8201", "Propio borrador", autorId, "borrador");
        datos.crearProyecto("PRY-2026-8202", "Propio enviado", autorId, "enviado");
        String token = acceso(AUTOR);

        esperarVacio(get("/api/v1/proyectos/mios")
                .param("bandeja", "proyectos")
                .param("estado", "borrador"), token);
        esperarVacio(get("/api/v1/proyectos/mios")
                .param("bandeja", "borradores")
                .param("estado", "enviado"), token);

        assertThat(estadosDe(get("/api/v1/proyectos/mios")
                        .param("bandeja", "proyectos")
                        .param("estado", "borrador", "enviado"), token))
                .containsExactly("enviado");
        assertThat(estadosDe(get("/api/v1/proyectos/mios")
                        .param("bandeja", "borradores")
                        .param("estado", "borrador", "enviado"), token))
                .containsExactly("borrador");
    }

    @Test
    void estadoYBandejaDesconocidosSonSolicitudInvalida() throws Exception {
        String token = acceso(AUTOR);

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("estado", "inventado")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.path").value("/api/v1/proyectos/mios"));
        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("bandeja", "inventada")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.path").value("/api/v1/proyectos/mios"));
    }

    @Test
    void administradorCorrienteNoEntraPeroNivelSuperiorConservaSuVistaDeAutor() throws Exception {
        long administradorId = datos.crearUsuario(
                ADMIN, "Administrador Corriente", PASSWORD,
                RoleName.ADMINISTRADOR, true, "aprobada");
        long nivelSuperiorId = datos.crearUsuario(
                NIVEL_SUPERIOR, "Propietario", PASSWORD,
                RoleName.ADMINISTRADOR, true, "aprobada");
        jdbcTemplate.update("""
                UPDATE users
                   SET superadmin = TRUE,
                       superadmin_granted_by = id,
                       superadmin_granted_at = CURRENT_TIMESTAMP
                 WHERE id = ?
                """, nivelSuperiorId);

        String tokenAdministrador = acceso(ADMIN);
        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .header("Authorization", "Bearer " + tokenAdministrador))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + tokenAdministrador))
                .andExpect(status().isForbidden());

        String tokenNivelSuperior = acceso(NIVEL_SUPERIOR);
        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .header("Authorization", "Bearer " + tokenNivelSuperior))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + tokenNivelSuperior))
                .andExpect(status().isOk());

        assertThat(administradorId).isNotEqualTo(nivelSuperiorId);
    }

    @Test
    void suspensionTotalPosteriorAlTokenInvalidaLasDosLecturas() throws Exception {
        String token = acceso(AUTOR);

        jdbcTemplate.update("UPDATE users SET suspension = 'envio' WHERE id = ?", autorId);
        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        jdbcTemplate.update("UPDATE users SET suspension = 'total' WHERE id = ?", autorId);
        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elRolRetiradoDespuesDeEmitirElTokenSeRevalidaEnBase() throws Exception {
        String token = acceso(AUTOR);
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", autorId);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = 'ADMINISTRADOR'
                """, autorId);

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void laPaginacionSeTopaYLaPaginaNegativaSeNormaliza() throws Exception {
        for (int indice = 0; indice < 105; indice++) {
            datos.crearProyecto(
                    "PRY-2026-" + (9000 + indice),
                    "Proyecto propio " + indice,
                    autorId,
                    "enviado");
        }
        for (int indice = 0; indice < 7; indice++) {
            datos.crearProyecto(
                    "PRY-2026-" + (9200 + indice),
                    "Proyecto ajeno " + indice,
                    otroAutorId,
                    "enviado");
        }
        String token = acceso(AUTOR);

        String primera = mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("size", "10000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(100))
                .andExpect(jsonPath("$.page.size").value(100))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(105))
                .andExpect(jsonPath("$.page.totalPages").value(2))
                .andReturn().getResponse().getContentAsString();

        String segunda = mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("page", "1")
                        .param("size", "10000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.page.number").value(1))
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("page", "-1")
                        .param("size", "7")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(7))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(7));

        Set<String> codigosPrimera = codigosDe(objectMapper.readTree(primera));
        Set<String> codigosSegunda = codigosDe(objectMapper.readTree(segunda));
        assertThat(codigosPrimera).doesNotContainAnyElementsOf(codigosSegunda);
        assertThat(codigosPrimera).allMatch(codigo -> codigo.compareTo("PRY-2026-9200") < 0);
        assertThat(codigosSegunda).allMatch(codigo -> codigo.compareTo("PRY-2026-9200") < 0);
    }

    @Test
    void lasBandejasSiguenCerradasSinToken() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/mios"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/proyectos/mios/cupo"))
                .andExpect(status().isUnauthorized());
    }

    private Escenario escenarioConFacetas() {
        long objetivo = datos.crearProyecto(
                "PRY-2026-8101", "Manglar centinela", autorId, "enviado", 1);
        long control = datos.crearProyecto(
                "PRY-2026-8102", "Arrecifes de control", autorId, "enviado", 40);
        long ajeno = datos.crearProyecto(
                "PRY-2026-8103", "Manglar intrusoazul", otroAutorId, "enviado", 1);

        jdbcTemplate.update("UPDATE projects SET group_id = ? WHERE id IN (?, ?)",
                grupoId, objetivo, ajeno);
        jdbcTemplate.update("""
                UPDATE projects
                   SET category_id = ?, group_id = NULL, municipality_id = NULL, year = 2024
                 WHERE id = ?
                """, idDeOtraCategoria(), control);
        return new Escenario("PRY-2026-8101", "PRY-2026-8102");
    }

    private void esperarSolo(String parametro, Object valor, String codigo, String token)
            throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param(parametro, String.valueOf(valor))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].codigo").value(codigo))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    private void esperarVacio(MockHttpServletRequestBuilder solicitud, String token)
            throws Exception {
        mockMvc.perform(solicitud.header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    private Set<String> codigosDe(MockHttpServletRequestBuilder solicitud, String token)
            throws Exception {
        String cuerpo = mockMvc.perform(solicitud.header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return codigosDe(objectMapper.readTree(cuerpo));
    }

    private static Set<String> codigosDe(JsonNode cuerpo) {
        Set<String> codigos = new HashSet<>();
        cuerpo.get("content").forEach(fila -> codigos.add(fila.get("codigo").asText()));
        return codigos;
    }

    private Set<String> estadosDe(MockHttpServletRequestBuilder solicitud, String token)
            throws Exception {
        String cuerpo = mockMvc.perform(solicitud.header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Set<String> estados = new HashSet<>();
        objectMapper.readTree(cuerpo).get("content")
                .forEach(fila -> estados.add(fila.get("estado").asText()));
        return estados;
    }

    private Long idDeCategoria(String slug) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = ?", Long.class, slug);
    }

    private Long idDeOtraCategoria() {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug <> 'ing' ORDER BY id LIMIT 1", Long.class);
    }

    private Long idDeAsignaturaDelGrupo() {
        return jdbcTemplate.queryForObject(
                "SELECT subject_id FROM academic_groups WHERE id = ?", Long.class, grupoId);
    }

    private Long idDeFacultadDelGrupo() {
        return jdbcTemplate.queryForObject(
                "SELECT faculty_id FROM subjects WHERE id = ?", Long.class, idDeAsignaturaDelGrupo());
    }

    private Long idDeEntidadDelGrupo() {
        return jdbcTemplate.queryForObject(
                "SELECT university_id FROM faculties WHERE id = ?", Long.class,
                idDeFacultadDelGrupo());
    }

    private Long idDeMunicipio(String codigoDane) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = ?", Long.class, codigoDane);
    }

    private Long idDeDepartamento(String codigoDane) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM departments WHERE dane_code = ?", Long.class, codigoDane);
    }

    private Long idDeRegion(String slug) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM regions WHERE slug = ?", Long.class, slug);
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }

    private record Escenario(String codigoObjetivo, String codigoControl) {
    }
}
