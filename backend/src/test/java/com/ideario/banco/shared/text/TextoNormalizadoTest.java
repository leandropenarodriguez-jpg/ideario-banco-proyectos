package com.ideario.banco.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.support.IntegracionApiTest;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * La prueba que sostiene la duplicación.
 *
 * <p>La normalización está escrita dos veces —en Java y en la migración V20— por
 * un motivo concreto: el término lo normaliza el cliente para que el índice de
 * la base pueda usarse, y la columna la normaliza la base. Si las dos formas
 * dejaran de coincidir, el buscador no daría error: simplemente dejaría de
 * encontrar cosas, y nadie sabría desde cuándo.
 *
 * <p>Por eso esta prueba corre contra la base de verdad y no contra una copia de
 * la tabla de acentos: comparar la implementación consigo misma no probaría nada.
 */
class TextoNormalizadoTest extends IntegracionApiTest {

    /**
     * Casos reales de la plataforma, no letras sueltas: nombres de municipios y
     * de facultades del Caribe, códigos de proyecto y los dos comodines del
     * {@code LIKE}, que tienen que atravesar la normalización sin tocarse.
     */
    private static final List<String> MUESTRAS = List.of(
            "Ciénaga Grande de Santa Marta",
            "Ingeniería y Tecnología",
            "Universidad del Magdalena",
            "La Guajira",
            "MAGDALENA",
            "CIÉNAGA",
            "Ñoño Peñaloza",
            "María José Andrade",
            "Camión ágil",
            "Açaí",
            "Über",
            "PRY-2026-0001",
            "Cobertura del 100% de la red",
            "guion_bajo",
            "  espacios  alrededor  ",
            "");

    @Test
    void laNormalizacionDeJavaCoincideConLaDeLaBase() {
        for (String muestra : MUESTRAS) {
            String enLaBase = jdbcTemplate.queryForObject(
                    "SELECT ideario_normaliza(?)", String.class, muestra);

            assertThat(TextoNormalizado.de(muestra))
                    .as("normalización de «%s»", muestra)
                    .isEqualTo(enLaBase);
        }
    }

    /** Nulo entra y sale igual por los dos lados; no se convierte en cadena vacía. */
    @Test
    void elNuloAtraviesaLasDosImplementaciones() {
        String enLaBase = jdbcTemplate.queryForObject(
                "SELECT ideario_normaliza(NULL::TEXT)", String.class);

        assertThat(enLaBase).isNull();
        assertThat(TextoNormalizado.de(null)).isNull();
    }
}
