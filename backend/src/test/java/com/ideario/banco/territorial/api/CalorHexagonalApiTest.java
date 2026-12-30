package com.ideario.banco.territorial.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * El mapa de calor hexagonal.
 *
 * <p>Lo que se defiende aquí no es que la mancha se pinte bonita: es que
 * <strong>no cuente lo que no debe</strong>. Un recuento por zonas hecho sobre
 * proyectos sin publicar revela por agregación lo que la ficha esconde, y esa
 * fuga es más difícil de ver que devolver el proyecto entero.
 */
class CalorHexagonalApiTest extends IntegracionApiTest {

    private long autorId;
    private long grupoId;

    @org.springframework.beans.factory.annotation.Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                "laura.meza@unimagdalena.edu.co", "Laura Meza",
                "Demo.Ideario2026", RoleName.ESTUDIANTE, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
    }

    /** Sin datos suficientes el calor no se dibuja, y se dice por qué. */
    @Test
    void sinVolumenSuficienteElCalorNoSeDibujaYExplicaElMotivo() throws Exception {
        datos.crearProyecto("PRY-2026-9001", "Uno solo", autorId, "publicado");

        mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(false))
                .andExpect(jsonPath("$.motivo").isNotEmpty())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    /**
     * La prueba que importa: un anónimo no puede deducir por el recuento cuántos
     * proyectos sin publicar hay. Se siembran muchos borradores y ninguno debe
     * entrar en la cuenta.
     */
    @Test
    void unAnonimoNoCuentaLosProyectosQueNoPuedeVer() throws Exception {
        for (int i = 0; i < 40; i++) {
            datos.crearProyecto("PRY-2026-91" + String.format("%02d", i), "Borrador", autorId, "borrador");
        }

        mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", "6"))
                .andExpect(status().isOk())
                // Cuarenta borradores no pueden producir una mancha: para el
                // anónimo el sistema está vacío.
                .andExpect(jsonPath("$.disponible").value(false))
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    /** El zoom decide el tamaño de la celda, y el servidor lo dice en la respuesta. */
    @Test
    void elZoomDecideLaResolucionYLaRespuestaLaDeclara() throws Exception {
        String lejos = mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolucion").value(0))
                .andReturn().getResponse().getContentAsString();

        String cerca = mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", "14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolucion").value(3))
                .andReturn().getResponse().getContentAsString();

        assertThat(lejos).isNotEqualTo(cerca);
    }

    /** Un zoom absurdo se acota en vez de reventar: alejarse no es un error. */
    @Test
    void unZoomFueraDeRangoNoRompeLaPeticion() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", "-40"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolucion").value(0));

        mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolucion").value(3));
    }

    /** La ruta es pública, como el resto del mapa. */
    @Test
    void laRutaEsPublica() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/calor"))
                .andExpect(status().isOk());
    }

    /**
     * Los marcadores no son calor: una sola ubicación debe seguir visible y
     * quedar exactamente en el centro calculado de su celda.
     */
    @Test
    void unSoloProyectoProduceUnMarcadorAgregadoAunqueNoHayaCalor() throws Exception {
        long proyecto = datos.crearProyecto(
                "PRY-2026-AG01", "Marcador persistente", autorId, "publicado");
        consentirPublicacion(proyecto);

        mockMvc.perform(get("/api/v1/mapa/agregados").param("zoom", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolucion").value(1))
                .andExpect(jsonPath("$.ladoEnKilometros").value(20.0))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].indice").isNotEmpty())
                .andExpect(jsonPath("$.content[0].proyectos").value(1))
                .andExpect(jsonPath("$.content[0].latitud").isNumber())
                .andExpect(jsonPath("$.content[0].longitud").isNumber());
    }

    /** Los filtros se aplican antes de agrupar y nunca dejan conteos viejos. */
    @Test
    void losMarcadoresAgregadosSeRecalculanConLosFiltros() throws Exception {
        long proyecto2025 = datos.crearProyecto(
                "PRY-2026-AG02", "Proyecto 2025", autorId, "publicado");
        long proyecto2026 = datos.crearProyecto(
                "PRY-2026-AG03", "Proyecto 2026", autorId, "publicado");
        consentirPublicacion(proyecto2025);
        consentirPublicacion(proyecto2026);
        jdbcTemplate.update("UPDATE projects SET year = 2025 WHERE id = ?", proyecto2025);
        jdbcTemplate.update("UPDATE projects SET year = 2026 WHERE id = ?", proyecto2026);

        mockMvc.perform(get("/api/v1/mapa/agregados").param("zoom", "12").param("ano", "2025"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolucion").value(3))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].proyectos").value(1));
    }

    /** La ruta progresiva es pública, pero su agregado respeta el alcance público. */
    @Test
    void losAgregadosPublicosNoRevelanBorradores() throws Exception {
        datos.crearProyecto("PRY-2026-AG04", "No visible", autorId, "borrador");

        mockMvc.perform(get("/api/v1/mapa/agregados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    /** El índice hexagonal se rellena solo, y todos los municipios lo tienen. */
    @Test
    void todosLosMunicipiosTienenSuIndiceHexagonalCalculado() {
        Integer sinIndice = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM municipalities
                WHERE hex_regional IS NULL OR hex_departamental IS NULL
                   OR hex_municipal IS NULL OR hex_detalle IS NULL
                """, Integer.class);

        assertThat(sinIndice).isZero();
    }

    /**
     * El caso que faltaba: <strong>cuando el calor sí se dibuja</strong>.
     *
     * <p>Todas las demás pruebas de esta clase comprueban que el mapa se niega
     * a pintar, y por debajo del mínimo el servicio devuelve la lista vacía sin
     * llegar a consultar. Es decir: la consulta de agregación no se ejecutaba en
     * ninguna prueba, y así viajó a producción con un `GROUP BY` pegado al
     * `ORDER BY` que reventaba con 500 en cuanto alguien tenía datos
     * suficientes para verlo.
     *
     * <p>Se siembran veintiún proyectos repartidos en tres municipios para
     * superar los tres umbrales a la vez.
     */
    @Test
    void conVolumenSuficienteDevuelveLosHexagonosContados() throws Exception {
        String admin = "admin.calor@ideario.edu.co";
        datos.crearUsuario(admin, "Administradora Calor", "Adm1n.Ideario2026",
                RoleName.ADMINISTRADOR, true, "aprobada");

        sembrarEn("47001", 9, 500);   // Santa Marta
        sembrarEn("08001", 7, 600);   // Barranquilla
        sembrarEn("13001", 5, 700);   // Cartagena

        String cuerpo = mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", "6")
                        .header("Authorization", "Bearer " + acceso(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.motivo").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        var hexagonos = objectMapper.readTree(cuerpo).get("content");
        assertThat(hexagonos).isNotEmpty();

        long contados = 0;
        for (var hexagono : hexagonos) {
            assertThat(hexagono.get("indice").asText()).isNotBlank();
            // Seis vértices, sin repetir el primero: el anillo lo cierra el
            // cliente al armar el polígono.
            assertThat(hexagono.get("vertices")).hasSize(6);

            for (var vertice : hexagono.get("vertices")) {
                // El orden es [latitud, longitud] —al revés que el GeoJSON— y el
                // cliente cuenta con ello para invertirlo. Si alguna vez se
                // cambia aquí sin cambiarlo allí, el mapa no dará error: dibujará
                // el Caribe en mitad del océano Índico. Por eso se fija.
                assertThat(vertice.get(0).asDouble())
                        .as("la primera componente tiene que ser la latitud")
                        .isBetween(6.0, 14.5);
                assertThat(vertice.get(1).asDouble())
                        .as("la segunda componente tiene que ser la longitud")
                        .isBetween(-83.0, -70.0);
            }
            contados += hexagono.get("proyectos").asLong();
        }
        assertThat(contados)
                .as("ningún proyecto ubicable puede perderse al agrupar por celda")
                .isEqualTo(21L);
    }

    /** La consulta se arma por resolución, así que hay que probarlas todas. */
    @Test
    void todasLasResolucionesConsultanSinRomperse() throws Exception {
        String admin = "admin.resoluciones@ideario.edu.co";
        datos.crearUsuario(admin, "Administradora Resoluciones", "Adm1n.Ideario2026",
                RoleName.ADMINISTRADOR, true, "aprobada");

        sembrarEn("47001", 9, 800);
        sembrarEn("08001", 7, 900);
        sembrarEn("13001", 5, 1000);
        String token = acceso(admin);

        for (String zoom : new String[] {"4", "6", "9", "13"}) {
            mockMvc.perform(get("/api/v1/mapa/calor").param("zoom", zoom)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.disponible").value(true))
                    .andExpect(jsonPath("$.content").isNotEmpty());
        }
    }

    private void sembrarEn(String codigoDaneMunicipio, int cuantos, int desde) {
        for (int i = 0; i < cuantos; i++) {
            long id = datos.crearProyecto(
                    "PRY-2026-9" + (desde + i), "Proyecto " + (desde + i), autorId, "publicado");
            jdbcTemplate.update("""
                    UPDATE projects SET municipality_id =
                        (SELECT id FROM municipalities WHERE dane_code = ?)
                    WHERE id = ?
                    """, codigoDaneMunicipio, id);
        }
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .post("/api/v1/auth/login")
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"" + correo
                                        + "\",\"password\":\"Adm1n.Ideario2026\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }

    // ----- Capa departamental --------------------------------------------------

    /**
     * El recuento por departamento sale con su código DANE, que es la clave con
     * la que el cliente lo une a la geometría. Sin él habría que casar por
     * nombre, y los nombres bailan.
     */
    @Test
    void elRecuentoPorDepartamentoLlevaElCodigoDane() throws Exception {
        long publicado = datos.crearProyecto("PRY-2026-9301", "Publicado", autorId, "publicado");
        // RN-006: publicado no basta, hace falta el consentimiento del autor.
        // Sin él el proyecto sigue siendo invisible para un anónimo, y eso es
        // justo lo que debe ocurrir.
        consentirPublicacion(publicado);

        mockMvc.perform(get("/api/v1/mapa/departamentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].codigoDane").isNotEmpty())
                .andExpect(jsonPath("$.content[0].proyectos").isNumber());
    }

    /** La misma regla que el calor: un anónimo no cuenta lo que no puede ver. */
    @Test
    void unAnonimoNoCuentaBorradoresEnElRecuentoPorDepartamento() throws Exception {
        datos.crearProyecto("PRY-2026-9302", "Borrador", autorId, "borrador");

        mockMvc.perform(get("/api/v1/mapa/departamentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void laRutaDepartamentalEsPublica() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/departamentos"))
                .andExpect(status().isOk());
    }

    /**
     * Publicado sin consentimiento sigue sin contar. Es la doble condición de
     * RN-006 y aquí importa el doble: un recuento por zonas que incluyera
     * proyectos sin permiso del autor publicaría por agregación lo que la ficha
     * no publica.
     */
    @Test
    void unPublicadoSinConsentimientoNoEntraEnElRecuento() throws Exception {
        datos.crearProyecto("PRY-2026-9303", "Sin consentimiento", autorId, "publicado");

        mockMvc.perform(get("/api/v1/mapa/departamentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    private void consentirPublicacion(long proyectoId) {
        jdbcTemplate.update("""
                INSERT INTO publication_consents (project_id, accepted_by, accepted, consent_version)
                VALUES (?, ?, TRUE, 'tratamiento-datos-v1')
                """, proyectoId, autorId);
    }
}
