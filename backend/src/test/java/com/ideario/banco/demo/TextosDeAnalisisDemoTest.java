package com.ideario.banco.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * La rúbrica sembrada tiene que leerse <strong>exactamente igual</strong> que la
 * que produce el sistema.
 *
 * <p>Esta prueba nace de un fallo real: la escribí con la forma de la salida
 * cruda del motor —{@code origenTipo} plano y minúsculas— cuando
 * {@code result_json} guarda un {@code ResultadoDelAnalisis} ya serializado, con
 * {@code origen} anidado y claves de enum en mayúscula. Las dos son JSON válido
 * y ninguna herramienta se queja; lo que pasa es que la pantalla se queda sin
 * poder leer la cita, que es justo lo único que hace auditable el análisis.
 */
class TextosDeAnalisisDemoTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private ResultadoDelAnalisis leer(boolean limpio) throws Exception {
        return objectMapper.readValue(
                TextosDeAnalisisDemo.rubrica(limpio, List.of("titulo", "metodologia")),
                ResultadoDelAnalisis.class);
    }

    @Test
    void laRubricaLimpiaSeLeeConLasSeisDimensiones() throws Exception {
        ResultadoDelAnalisis resultado = leer(true);

        assertThat(resultado.dimensiones()).hasSize(DimensionDeRubrica.values().length);
        assertThat(resultado.modelo()).isEqualTo(TextosDeAnalisisDemo.MODELO);
    }

    @Test
    void cadaHallazgoLlegaConSuCitaResuelta() throws Exception {
        // Si `origen` llegara nulo, la pantalla reventaría al pintar la cita.
        assertThat(leer(true).dimensiones())
                .allSatisfy(dimension -> assertThat(dimension.hallazgos())
                        .allSatisfy(hallazgo -> {
                            assertThat(hallazgo.origen()).isNotNull();
                            assertThat(hallazgo.origen().referencia()).isNotBlank();
                        }));
    }

    @Test
    void lasCitasApuntanSoloACamposQueSeLePasaron() throws Exception {
        // Una cita a un campo que el proyecto no tiene es exactamente lo que el
        // verificador existe para tumbar: no se siembra ni de demostración.
        assertThat(leer(true).dimensiones())
                .allSatisfy(dimension -> assertThat(dimension.hallazgos())
                        .allSatisfy(hallazgo -> assertThat(hallazgo.origen().referencia())
                                .isIn("titulo", "metodologia")));
    }

    @Test
    void elCasoConHuecosTraeUnaAusenteYUnaDeConfianzaBaja() throws Exception {
        // Es el caso que de verdad hay que saber leer, y el que en automático
        // provoca una devolución en vez de una aprobación.
        ResultadoDelAnalisis resultado = leer(false);

        assertThat(resultado.dimensiones())
                .filteredOn(d -> d.estado() == Estado.AUSENTE)
                .hasSize(1)
                .allSatisfy(d -> {
                    assertThat(d.valoracion()).isEmpty();
                    assertThat(d.hallazgos()).isEmpty();
                });

        assertThat(resultado.dimensiones())
                .anyMatch(d -> d.confianza() == ResultadoDelAnalisis.Confianza.BAJA);
    }

    @Test
    void elModeloDiceQueEsUnaDemostracion() throws Exception {
        // La pantalla enseña el nombre del modelo. Que diga lo que es impide
        // confundir esto con la salida de un proveedor real.
        assertThat(leer(false).modelo()).contains("demostracion");
    }
}
