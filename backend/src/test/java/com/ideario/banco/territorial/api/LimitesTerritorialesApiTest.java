package com.ideario.banco.territorial.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.ideario.banco.support.IntegracionApiTest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * El contorno del territorio.
 *
 * <p>Lo que se defiende aquí es que el mapa dibuje el Caribe entero
 * <strong>aunque no haya un solo proyecto</strong>. El territorio no es un dato
 * de un proyecto: es el marco dentro del que se cuentan, y un contorno que
 * aparece y desaparece según el filtro se lee como un fallo de carga.
 */
class LimitesTerritorialesApiTest extends IntegracionApiTest {

    /** Los ocho códigos DANE que siembra V16. */
    private static final List<String> CARIBE =
            List.of("08", "13", "20", "23", "44", "47", "70", "88");

    @org.springframework.beans.factory.annotation.Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @BeforeEach
    void vaciarProyectos() {
        datos.limpiar();
    }

    /** Sin un solo proyecto en el sistema, el territorio sigue estando. */
    @Test
    void devuelveElPaisYLosOchoDepartamentosAunqueNoHayaProyectos() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/limites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pais.poligonos").isNotEmpty())
                .andExpect(jsonPath("$.departamentos.length()").value(CARIBE.size()));
    }

    /**
     * Cada departamento llega con su código DANE y con el identificador de la
     * tabla, no con uno inventado en el archivo: es lo que permite unirlo
     * después con el recuento de {@code /departamentos}.
     */
    @Test
    void cadaDepartamentoLlevaSuCodigoDaneYElIdentificadorDeLaTabla() throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/mapa/limites"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        List<String> codigos = new ArrayList<>();
        for (JsonNode departamento : objectMapper.readTree(cuerpo).get("departamentos")) {
            String codigo = departamento.get("codigoDane").asText();
            codigos.add(codigo);

            Long esperado = jdbcTemplate.queryForObject(
                    "SELECT id FROM departments WHERE dane_code = ?", Long.class, codigo);
            assertThat(departamento.get("id").asText())
                    .as("el id del departamento %s tiene que ser el de la tabla", codigo)
                    .isEqualTo(String.valueOf(esperado));
        }

        assertThat(codigos).containsExactlyInAnyOrderElementsOf(CARIBE);
    }

    /**
     * El orden es [longitud, latitud], como manda el GeoJSON.
     *
     * <p>Es la equivocación clásica y no da error en ninguna capa: el mapa
     * simplemente dibuja el Caribe en mitad de Somalia. Por eso se comprueba
     * que las coordenadas caigan dentro de la caja del Caribe colombiano.
     */
    @Test
    void lasCoordenadasVienenEnLongitudLatitudYCaenEnElCaribe() throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/mapa/limites"))
                .andReturn().getResponse().getContentAsString();

        for (JsonNode departamento : objectMapper.readTree(cuerpo).get("departamentos")) {
            for (JsonNode parte : departamento.get("poligonos")) {
                for (JsonNode anillo : parte) {
                    for (JsonNode punto : anillo) {
                        double longitud = punto.get(0).asDouble();
                        double latitud = punto.get(1).asDouble();
                        assertThat(longitud).isBetween(-82.0, -71.0);
                        assertThat(latitud).isBetween(6.9, 13.5);
                    }
                }
            }
        }
    }

    /**
     * El archipiélago tiene que estar dentro del recorte del país. Si no, el
     * velo gris lo taparía y San Andrés desaparecería del mapa de una
     * plataforma que lo cuenta entre sus ocho departamentos.
     */
    @Test
    void elContornoDelPaisIncluyeElArchipielago() throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/mapa/limites"))
                .andReturn().getResponse().getContentAsString();

        boolean hayIsla = false;
        for (JsonNode parte : objectMapper.readTree(cuerpo).get("pais").get("poligonos")) {
            for (JsonNode punto : parte.get(0)) {
                if (punto.get(0).asDouble() < -81.0 && punto.get(1).asDouble() > 12.0) {
                    hayIsla = true;
                }
            }
        }

        assertThat(hayIsla)
                .as("el contorno del país tiene que llegar hasta San Andrés")
                .isTrue();
    }

    /** La ruta es pública, como el resto del mapa. */
    @Test
    void laRutaEsPublica() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/limites")).andExpect(status().isOk());
    }

    /** Trescientos kilobytes que no cambian no se mandan dos veces. */
    @Test
    void declaraSuVersionYPermiteQueElClienteLaConserve() throws Exception {
        String etiqueta = mockMvc.perform(get("/api/v1/mapa/limites"))
                .andExpect(status().isOk())
                .andExpect(header().exists("ETag"))
                .andExpect(header().string("Cache-Control",
                        org.hamcrest.Matchers.containsString("max-age")))
                .andReturn().getResponse().getHeader("ETag");

        mockMvc.perform(get("/api/v1/mapa/limites").header("If-None-Match", etiqueta))
                .andExpect(status().isNotModified())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .as("un 304 no lleva cuerpo")
                        .isEmpty());
    }

    /** Una versión vieja sí recibe el territorio otra vez. */
    @Test
    void unaVersionQueNoCoincideRecibeElTerritorioDeNuevo() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/limites").header("If-None-Match", "\"de-otro-tiempo\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departamentos.length()").value(CARIBE.size()));
    }

    /**
     * El territorio no depende de lo que se pueda ver.
     *
     * <p>Es la diferencia con {@code /departamentos}: aquel <em>debe</em>
     * ocultar lo que el anónimo no puede ver, porque cuenta proyectos. Este
     * dibuja límites administrativos publicados por el DANE, y esconderlos no
     * protegería nada.
     */
    @Test
    void elTerritorioNoCambiaAunqueHayaProyectosOcultos() throws Exception {
        String vacio = mockMvc.perform(get("/api/v1/mapa/limites"))
                .andReturn().getResponse().getContentAsString();

        long autorId = datos.crearUsuario(
                "ruta.mapa@unimagdalena.edu.co", "Ruta Mapa", "Demo.Ideario2026",
                com.ideario.banco.user.domain.RoleName.ESTUDIANTE, true, "aprobada");
        datos.crearProyecto("PRY-2026-9401", "Oculto", autorId, "borrador");

        String conBorrador = mockMvc.perform(get("/api/v1/mapa/limites"))
                .andReturn().getResponse().getContentAsString();

        assertThat(conBorrador).isEqualTo(vacio);
    }
}
