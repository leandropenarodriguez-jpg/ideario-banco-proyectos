package com.ideario.banco.valuechain.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.valuechain.domain.DatosDeCadenaParaRevision;
import com.ideario.banco.valuechain.repository.CadenaDeValorRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * La cadena de valor MGA: recorrido HTTP y ataques.
 *
 * <p>Lo que se comprueba aquí no es que se guarde: es que <strong>no se pueda
 * guardar mal</strong>. Un grafo con referencias rotas, un cuerpo que intenta
 * agotar la memoria, un proyecto ajeno, y dos escrituras a la vez.
 */
class CadenaDeValorApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO = "carlos.pino@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CadenaDeValorRepository cadenas;

    private long autorId;
    private long proyectoId;
    private long proyectoAjenoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD,
                RoleName.ESTUDIANTE, true, "aprobada");
        long otroId = datos.crearUsuario(OTRO, "Carlos Pino", PASSWORD,
                RoleName.ESTUDIANTE, true, "aprobada");

        proyectoId = datos.crearProyecto("PRY-2026-0001", "Propio", autorId, "borrador");
        proyectoAjenoId = datos.crearProyecto("PRY-2026-0002", "Ajeno", otroId, "borrador");
    }

    // ----- la migración de los objetivos que ya existían ----------------------

    /**
     * Comprueba la sentencia de migración de la V30, no su ejecución histórica:
     * las pruebas corren sobre una base recién truncada, así que aquella ya se
     * ejecutó sobre cero filas. Lo que importa es que la sentencia no pierda
     * ninguno y conserve el orden, y eso sí se puede provocar.
     */
    @Test
    void laMigracionDeObjetivosNoPierdeNingunoYConservaElOrden() {
        jdbcTemplate.update("""
                UPDATE projects SET specific_objectives = ARRAY[
                    'Caracterizar la cadena productiva',
                    'Diseñar el protocolo de acopio',
                    'Validar el modelo con productores'
                ] WHERE id = ?
                """, proyectoId);

        int insertados = jdbcTemplate.update("""
                INSERT INTO project_specific_objectives (project_id, description, position)
                SELECT proyecto.id, trim(entrada.valor), (entrada.orden - 1)::SMALLINT
                FROM projects proyecto
                CROSS JOIN LATERAL unnest(proyecto.specific_objectives)
                    WITH ORDINALITY AS entrada(valor, orden)
                WHERE proyecto.id = ?
                  AND proyecto.specific_objectives IS NOT NULL
                  AND entrada.valor IS NOT NULL
                  AND length(trim(entrada.valor)) > 0
                """, proyectoId);

        // Tres entradas, tres filas. Una migración que nadie cuenta es una que
        // borró algo en silencio.
        assertThat(insertados).isEqualTo(3);

        List<String> guardados = jdbcTemplate.queryForList("""
                SELECT description FROM project_specific_objectives
                WHERE project_id = ? ORDER BY position
                """, String.class, proyectoId);

        assertThat(guardados).containsExactly(
                "Caracterizar la cadena productiva",
                "Diseñar el protocolo de acopio",
                "Validar el modelo con productores");
    }

    // ----- el reemplazo sustituye, no acumula --------------------------------

    @Test
    void elReemplazoSustituyeLaCadenaEnteraYNoLaAcumula() throws Exception {
        guardar(proyectoId, cadenaCompleta()).andExpect(status().isOk());
        assertThat(cuantos("project_products")).isEqualTo(1);
        assertThat(cuantos("project_activities")).isEqualTo(2);

        // La misma llamada otra vez: sigue habiendo una cadena, no dos.
        guardar(proyectoId, cadenaCompleta()).andExpect(status().isOk());
        assertThat(cuantos("project_products")).isEqualTo(1);
        assertThat(cuantos("project_activities")).isEqualTo(2);
        assertThat(cuantos("project_specific_objectives")).isEqualTo(1);
        assertThat(cuantos("project_indicators")).isEqualTo(1);
    }

    @Test
    void laCadenaSeLeeConLasRelacionesIntactas() throws Exception {
        guardar(proyectoId, cadenaCompleta()).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/proyectos/{id}/cadena-de-valor", proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.causas.length()").value(2))
                .andExpect(jsonPath("$.causas[0].directa").value(true))
                .andExpect(jsonPath("$.causas[1].directa").value(false))
                .andExpect(jsonPath("$.causas[1].indiceDelPadre").value(0))
                .andExpect(jsonPath("$.objetivos[0].indiceDeLaCausa").value(0))
                .andExpect(jsonPath("$.productos[0].indiceDelObjetivo").value(0))
                .andExpect(jsonPath("$.actividades[1].indiceDelProducto").value(0))
                .andExpect(jsonPath("$.indicadores[0].tipo").value("producto"))
                .andExpect(jsonPath("$.indicadores[0].meta").value(120));
    }

    @Test
    void laLecturaDeRevisionUsaLosMismosIndicesQueElContratoEditable() throws Exception {
        guardar(proyectoId, cadenaCompleta()).andExpect(status().isOk());

        DatosDeCadenaParaRevision cadena = cadenas.leerParaRevision(proyectoId);

        assertThat(cadena.causas()).hasSize(2);
        assertThat(cadena.causas()).extracting(DatosDeCadenaParaRevision.Causa::indice)
                .containsExactly(0, 1);
        assertThat(cadena.causas().get(1).indiceDeLaCausaPadre()).isEqualTo(0);

        assertThat(cadena.objetivos()).singleElement().satisfies(objetivo -> {
            assertThat(objetivo.indice()).isZero();
            assertThat(objetivo.indiceDeLaCausa()).isZero();
        });
        assertThat(cadena.productos()).singleElement().satisfies(producto -> {
            assertThat(producto.indice()).isZero();
            assertThat(producto.indiceDelObjetivo()).isZero();
        });
        assertThat(cadena.actividades())
                .extracting(DatosDeCadenaParaRevision.Actividad::indice)
                .containsExactly(0, 1);
        assertThat(cadena.actividades())
                .allSatisfy(actividad -> assertThat(actividad.indiceDelProducto()).isZero());
        assertThat(cadena.indicadores()).singleElement().satisfies(indicador -> {
            assertThat(indicador.indice()).isZero();
            assertThat(indicador.indiceDelProducto()).isZero();
            assertThat(indicador.indiceDeLaActividad()).isNull();
            assertThat(indicador.unidad()).isEqualTo("t");
            assertThat(indicador.lineaBase()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(indicador.meta()).isEqualByComparingTo(new BigDecimal("120"));
        });
    }

    @Test
    void guardarUnaCadenaMarcaElProyectoComoQueYaLaDeclaro() throws Exception {
        assertThat(declaradaEn(proyectoId)).isNull();

        guardar(proyectoId, cadenaCompleta()).andExpect(status().isOk());

        assertThat(declaradaEn(proyectoId)).isNotNull();
    }

    @Test
    void guardarUnaCadenaVaciaNoMarcaNada() throws Exception {
        // Un proyecto anterior al modelo no puede pasar por uno que la rellenó
        // y la borró: son cosas distintas y la revisión les dice cosas distintas.
        guardar(proyectoId, "{}").andExpect(status().isOk());

        assertThat(declaradaEn(proyectoId)).isNull();
    }

    // ----- referencias rotas: se rechaza el envío entero ----------------------

    @Test
    void unProductoQueCuelgaDeUnObjetivoInexistenteTumbaElEnvioEntero() throws Exception {
        String roto = """
                {"objetivos":[{"descripcion":"Único objetivo"}],
                 "productos":[{"nombre":"Producto suelto","indiceDelObjetivo":7}]}
                """;

        guardar(proyectoId, roto).andExpect(status().isBadRequest());

        // Y no se escribió nada: ni el objetivo que sí era válido.
        assertThat(cuantos("project_specific_objectives")).isZero();
    }

    @Test
    void unaCausaIndirectaNoPuedeColgarDeOtraIndirecta() throws Exception {
        String tresNiveles = """
                {"causas":[
                    {"descripcion":"Directa"},
                    {"descripcion":"Indirecta","indiceDelPadre":0},
                    {"descripcion":"Nieta","indiceDelPadre":1}]}
                """;

        guardar(proyectoId, tresNiveles).andExpect(status().isBadRequest());
        assertThat(cuantos("project_problem_causes")).isZero();
    }

    @Test
    void unObjetivoNoPuedeAtacarUnaCausaIndirecta() throws Exception {
        // En la MGA los objetivos específicos salen de las causas DIRECTAS.
        String malAtado = """
                {"causas":[
                    {"descripcion":"Directa"},
                    {"descripcion":"Indirecta","indiceDelPadre":0}],
                 "objetivos":[{"descripcion":"Objetivo","indiceDeLaCausa":1}]}
                """;

        guardar(proyectoId, malAtado).andExpect(status().isBadRequest());
    }

    // ----- topes de tamaño ---------------------------------------------------

    @Test
    void unCuerpoQueSePasaDeLosTopesSeRechazaSinEscribirNada() throws Exception {
        StringBuilder objetivos = new StringBuilder("{\"objetivos\":[");
        for (int i = 0; i < 60; i++) {
            objetivos.append(i > 0 ? "," : "")
                    .append("{\"descripcion\":\"Objetivo ").append(i).append("\"}");
        }
        objetivos.append("]}");

        guardar(proyectoId, objetivos.toString()).andExpect(status().isBadRequest());
        assertThat(cuantos("project_specific_objectives")).isZero();
    }

    @Test
    void unTextoQueSePasaDeLoPermitidoSeRechazaEnVezDeRecortarse() throws Exception {
        // Recortar guardaría un texto distinto del que el autor escribió sin
        // decírselo, y lo descubriría al releer su proyecto meses después.
        String largo = "x".repeat(1001);
        guardar(proyectoId, "{\"objetivos\":[{\"descripcion\":\"" + largo + "\"}]}")
                .andExpect(status().isBadRequest());
    }

    // ----- seguridad ---------------------------------------------------------

    @Test
    void elProyectoAjenoRespondeCuatrocientosCuatroAlLeerYAlEscribir() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/{id}/cadena-de-valor", proyectoAjenoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNotFound());

        guardar(proyectoAjenoId, cadenaCompleta()).andExpect(status().isNotFound());
        assertThat(cuantos("project_products")).isZero();
    }

    @Test
    void unAdministradorPuedeLeerLaCadenaDeValorEnTransaccionDeSoloLectura() throws Exception {
        String admin = "admin.cadena@unimagdalena.edu.co";
        datos.crearUsuario(admin, "Administradora", PASSWORD,
                RoleName.ADMINISTRADOR, true, "aprobada");
        guardar(proyectoId, cadenaCompleta()).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/proyectos/{id}/cadena-de-valor", proyectoId)
                        .header("Authorization", "Bearer " + acceso(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[0].nombre").value("Centro de acopio dotado"));
    }

    @Test
    void unAnonimoNoPuedeNiLeerNiEscribirLaCadena() throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/{id}/cadena-de-valor", proyectoId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/proyectos/{id}/cadena-de-valor", proyectoId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cadenaCompleta()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void noSePuedeEditarLaCadenaDeUnProyectoQueYaNoEsEditable() throws Exception {
        jdbcTemplate.update("UPDATE projects SET status = 'publicado' WHERE id = ?", proyectoId);

        guardar(proyectoId, cadenaCompleta())
                .andExpect(status().is(org.hamcrest.Matchers.oneOf(409, 422)));

        assertThat(cuantos("project_products")).isZero();
    }

    @Test
    void elCuerpoNoAdmiteEstadoNiDuenoAunqueSeManden() throws Exception {
        String conVeneno = """
                {"estado":"publicado","ownerId":999,"derechos":["todo"],
                 "objetivos":[{"descripcion":"Objetivo legítimo"}]}
                """;

        guardar(proyectoId, conVeneno).andExpect(status().isOk());

        // El objetivo entró; el veneno no existe como campo, así que no llegó a
        // ninguna parte.
        assertThat(cuantos("project_specific_objectives")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId))
                .isEqualTo("borrador");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT owner_id FROM projects WHERE id = ?", Long.class, proyectoId))
                .isEqualTo(autorId);
    }

    // ----- concurrencia: el cerrojo compartido con la ficha -------------------

    @Test
    void dosReemplazosSimultaneosNoDejanLaCadenaMezclada() throws Exception {
        AtomicInteger correctos = new AtomicInteger();

        Callable<Void> guardarUna = () -> {
            try {
                guardar(proyectoId, cadenaCompleta());
                correctos.incrementAndGet();
            } catch (Exception noPudo) {
                // Que una falle es aceptable; lo que no lo es es que las dos
                // escriban a medias y quede una cadena que no envió nadie.
            }
            return null;
        };
        enParalelo(List.of(guardarUna, guardarUna));

        assertThat(correctos.get()).isGreaterThanOrEqualTo(1);
        // El invariante de verdad: haya pasado lo que haya pasado, queda UNA
        // cadena coherente y no la suma de las dos.
        assertThat(cuantos("project_specific_objectives")).isEqualTo(1);
        assertThat(cuantos("project_products")).isEqualTo(1);
        assertThat(cuantos("project_activities")).isEqualTo(2);
    }

    // ----- utilidades --------------------------------------------------------

    /** Dos causas, un objetivo, un producto, dos actividades y un indicador. */
    private static String cadenaCompleta() {
        return """
                {"causas":[
                    {"descripcion":"Baja capacidad de acopio"},
                    {"descripcion":"Sin cadena de frío","indiceDelPadre":0}],
                 "efectos":[{"descripcion":"Pérdida de producto"}],
                 "objetivos":[
                    {"descripcion":"Aumentar la capacidad de acopio","indiceDeLaCausa":0}],
                 "productos":[
                    {"nombre":"Centro de acopio dotado","indiceDelObjetivo":0}],
                 "actividades":[
                    {"nombre":"Adecuar la bodega","indiceDelProducto":0},
                    {"nombre":"Instalar el cuarto frío","indiceDelProducto":0}],
                 "indicadores":[
                    {"tipo":"producto","indiceDelPadre":0,
                     "nombre":"Toneladas acopiadas","unidad":"t",
                     "lineaBase":0,"meta":120,"acumulativo":true,"principal":true}]}
                """;
    }

    private ResultActions guardar(long proyecto, String cuerpo) throws Exception {
        return mockMvc.perform(put("/api/v1/proyectos/{id}/cadena-de-valor", proyecto)
                .header("Authorization", "Bearer " + acceso(AUTOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private Integer cuantos(String tabla) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tabla, Integer.class);
    }

    private java.sql.Timestamp declaradaEn(long proyecto) {
        return jdbcTemplate.queryForObject(
                "SELECT value_chain_declared_at FROM projects WHERE id = ?",
                java.sql.Timestamp.class, proyecto);
    }

    private static void enParalelo(List<Callable<Void>> tareas) throws Exception {
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(tareas.size());
        try {
            List<Future<Void>> pendientes = tareas.stream()
                    .map(tarea -> hilos.submit(() -> {
                        salida.await();
                        return tarea.call();
                    }))
                    .toList();

            salida.countDown();
            for (Future<Void> pendiente : pendientes) {
                pendiente.get(30, TimeUnit.SECONDS);
            }
        } finally {
            hilos.shutdownNow();
        }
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
