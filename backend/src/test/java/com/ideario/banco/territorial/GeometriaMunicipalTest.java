package com.ideario.banco.territorial;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.territorial.config.GeometriaMunicipal;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/**
 * La geometría municipal, contrastada contra la semilla y contra puntos reales.
 *
 * <p>No levanta el contexto de Spring ni necesita base de datos: el cargador es
 * un componente que solo depende del archivo del empaquetado, y comprobarlo así
 * cuesta milisegundos en vez de los minutos de un contenedor.
 */
class GeometriaMunicipalTest {

    private static GeometriaMunicipal geometria;

    @BeforeAll
    static void cargar() {
        geometria = new GeometriaMunicipal(new ObjectMapper());
    }

    @Test
    @DisplayName("Trae los 197 municipios del Caribe")
    void traeLosCientoNoventaYSiete() {
        assertThat(geometria.cuantosMunicipios()).isEqualTo(197);
    }

    /**
     * La prueba que ata el archivo al catálogo. Si alguien regenera la geometría
     * con otro recorte, o la V16 cambia su semilla, esto cae aquí y no en
     * producción con la comprobación territorial callada.
     */
    @Test
    @DisplayName("Sus códigos DANE son exactamente los que siembra la V16")
    void losCodigosCoincidenConLaSemilla() throws Exception {
        Set<String> semilla = codigosDeLaSemillaV16();

        assertThat(semilla).hasSize(197);
        assertThat(geometria.codigosConGeometria())
                .containsExactlyInAnyOrderElementsOf(semilla);
    }

    @Test
    @DisplayName("Un punto en el centro de Barranquilla cae dentro de Barranquilla")
    void puntoDentro() {
        assertThat(geometria.contiene("08001", 10.977961, -74.815546)).contains(true);
    }

    @Test
    @DisplayName("El centro de Barranquilla NO cae dentro de Santa Marta")
    void puntoFueraDelMunicipioEquivocado() {
        assertThat(geometria.contiene("47001", 10.977961, -74.815546)).contains(false);
    }

    @Test
    @DisplayName("Un municipio sin geometría responde vacío, no falso")
    void municipioDesconocido() {
        assertThat(geometria.contiene("99999", 10.0, -74.0)).isEmpty();
    }

    /**
     * Islas del Rosario pertenece a Cartagena y la simplificación se la comía:
     * de sus cincuenta piezas solo sobrevivían seis. Se resolvió añadiendo la
     * caja envolvente de cada pieza pequeña, y esta prueba es la que lo vigila.
     */
    /**
     * Coordenada tomada de una pieza insular real del archivo del DANE, no de un
     * atlas: las islas que administra Cartagena están al suroeste de la ciudad,
     * en torno a 9,7° de latitud.
     */
    @Test
    @DisplayName("Las islas de Cartagena siguen siendo Cartagena")
    void lasIslasNoSePierden() {
        assertThat(geometria.contiene("13001", 9.7370, -75.7469)).contains(true);
        assertThat(geometria.contiene("13001", 9.7818, -75.8725)).contains(true);
    }

    @Test
    @DisplayName("Providencia sigue siendo Providencia")
    void elArchipielagoSobrevive() {
        assertThat(geometria.contiene("88564", 13.3500, -81.3667)).contains(true);
    }

    @Test
    @DisplayName("La distancia al borde crece al alejarse del municipio")
    void distanciaAlBorde() {
        double cerca = geometria.distanciaAlBorde("08001", 10.977961, -74.815546).orElseThrow();
        double lejos = geometria.distanciaAlBorde("08001", 4.0, -74.0).orElseThrow();
        assertThat(lejos).isGreaterThan(cerca);
    }

    @Test
    @DisplayName("La distancia de un municipio desconocido es vacía")
    void distanciaDeDesconocido() {
        assertThat(geometria.distanciaAlBorde("99999", 10.0, -74.0)).isEmpty();
    }

    /** Los códigos DIVIPOLA del bloque de semilla de la V16. */
    private static Set<String> codigosDeLaSemillaV16() throws Exception {
        String sql;
        try (InputStream entrada = new ClassPathResource(
                "db/migration/V16__catalogo_territorial_del_caribe.sql").getInputStream()) {
            sql = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
        Matcher m = Pattern.compile("\\('\\d{2}', '(\\d{5})'").matcher(sql);
        Set<String> codigos = new HashSet<>();
        while (m.find()) {
            codigos.add(m.group(1));
        }
        return codigos;
    }
}
