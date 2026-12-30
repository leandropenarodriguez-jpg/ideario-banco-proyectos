package com.ideario.banco.territorial;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.support.IntegracionApiTest;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Lo que V16 dejó sembrado en la base, comprobado leyéndolo de vuelta.
 *
 * <p>Existe por dos motivos que se descubrieron construyendo el bloque. El
 * primero es la <strong>codificación</strong>: al sembrar 197 municipios desde
 * un archivo, un acento que se pierda entre el disco y la base produce
 * «AtlÃ¡ntico», y eso ya no se arregla editando —una migración aplicada no se
 * toca, hay que escribir otra—. El segundo es la <strong>cobertura</strong>: el
 * mapa se anuncia como del Caribe colombiano, y antes de V16 solo había cuatro
 * departamentos; si mañana alguien reescribe la semilla y se deja uno fuera, la
 * interfaz seguiría prometiendo un Caribe que no está.
 */
class CatalogoTerritorialSembradoTest extends IntegracionApiTest {

    /** Los ocho del Caribe colombiano. Si esta lista cambia, es una decisión, no un descuido. */
    private static final List<String> DEPARTAMENTOS_DEL_CARIBE = List.of(
            "Atlántico",
            "Bolívar",
            "Cesar",
            "Córdoba",
            "La Guajira",
            "Magdalena",
            "Sucre",
            "Archipiélago de San Andrés, Providencia y Santa Catalina");

    @Test
    void losOchoDepartamentosDelCaribeEstanSembrados() {
        List<String> sembrados = jdbcTemplate.queryForList(
                "SELECT name FROM departments ORDER BY name", String.class);

        assertThat(sembrados).containsExactlyInAnyOrderElementsOf(DEPARTAMENTOS_DEL_CARIBE);
    }

    /**
     * El acento tiene que sobrevivir el viaje del archivo a la base. Se compara
     * contra literales acentuados a propósito: si la migración llegara mal
     * codificada, la fila diría «AtlÃ¡ntico» y esta comparación fallaría, que es
     * justo lo que se quiere.
     */
    @Test
    void losNombresConservanSusAcentos() {
        List<String> conAcento = jdbcTemplate.queryForList("""
                SELECT name FROM departments
                WHERE name IN ('Atlántico', 'Bolívar', 'Córdoba')
                ORDER BY name
                """, String.class);

        assertThat(conAcento).containsExactly("Atlántico", "Bolívar", "Córdoba");

        // Y ningún nombre puede llevar la firma del texto mal descodificado.
        Integer estropeados = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT name FROM departments
                    UNION ALL
                    SELECT name FROM municipalities
                ) territorio
                WHERE name LIKE '%Ã%' OR name LIKE '%Â%' OR name LIKE '%ï¿½%'
                """, Integer.class);
        assertThat(estropeados).isZero();
    }

    @Test
    void cadaMunicipioCuelgaDeUnDepartamentoYTieneCoordenadasDelCaribe() {
        Integer huerfanos = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM municipalities municipio
                LEFT JOIN departments departamento ON departamento.id = municipio.department_id
                WHERE departamento.id IS NULL
                """, Integer.class);
        assertThat(huerfanos).isZero();

        // El Caribe colombiano cabe holgadamente en esta ventana. Una coordenada
        // fuera es un dato mal copiado, y en un mapa se ve como un punto perdido
        // en el océano.
        Integer fueraDeSitio = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM municipalities
                WHERE latitude NOT BETWEEN 7.0 AND 14.0
                   OR longitude NOT BETWEEN -82.0 AND -71.0
                """, Integer.class);
        assertThat(fueraDeSitio).isZero();
    }

    /** El código DANE identifica al municipio: dos iguales harían ambiguo el mapa. */
    @Test
    void losCodigosDaneNoSeRepiten() {
        Integer repetidos = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM (
                    SELECT dane_code FROM municipalities
                    GROUP BY dane_code HAVING COUNT(*) > 1
                ) duplicados
                """, Integer.class);
        assertThat(repetidos).isZero();
    }
}
