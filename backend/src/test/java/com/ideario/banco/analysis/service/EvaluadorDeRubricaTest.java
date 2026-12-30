package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Confianza;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Hallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.OrigenDelHallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * De la rúbrica al veredicto, que es el paso que decide si la máquina aprueba
 * un proyecto sin que nadie lo mire.
 */
class EvaluadorDeRubricaTest {

    private final EvaluadorDeRubrica evaluador = new EvaluadorDeRubrica();

    @Test
    void unaRubricaEnteraValoradaYSeguraAprueba() {
        VeredictoDelAnalisis veredicto = evaluador.veredicto(rubrica(todasIguales(
                Estado.VALORADA, Confianza.ALTA)));

        assertThat(veredicto.aprueba()).isTrue();
        assertThat(veredicto.motivo()).contains("análisis automático");
    }

    @Test
    void unaDimensionAusenteDevuelveElProyecto() {
        // Ausente significa que el proyecto no aporta con qué juzgar esa
        // dimensión. Aprobarlo igual sería aprobar lo que nadie ha leído.
        VeredictoDelAnalisis veredicto = evaluador.veredicto(
                rubrica(con(DimensionDeRubrica.IMPACTO, Estado.AUSENTE, Confianza.ALTA)));

        assertThat(veredicto.aprueba()).isFalse();
        assertThat(veredicto.motivo()).contains(DimensionDeRubrica.IMPACTO.titulo());
    }

    @Test
    void unaConfianzaBajaDevuelveElProyecto() {
        // El modelo dice que no está seguro. Convertir esa duda en una
        // aprobación firme es exactamente lo que no se puede hacer.
        VeredictoDelAnalisis veredicto = evaluador.veredicto(
                rubrica(con(DimensionDeRubrica.RIGOR, Estado.VALORADA, Confianza.BAJA)));

        assertThat(veredicto.aprueba()).isFalse();
        assertThat(veredicto.motivo()).contains(DimensionDeRubrica.RIGOR.titulo());
    }

    @Test
    void laConfianzaMediaNoBastaParaDevolver() {
        assertThat(evaluador.veredicto(rubrica(todasIguales(
                Estado.VALORADA, Confianza.MEDIA))).aprueba()).isTrue();
    }

    @Test
    void elMotivoDeLaDevolucionLlevaLasRecomendacionesParaElAutor() {
        // Devolver sin decir qué corregir deja al autor sin nada que hacer, que
        // es la misma regla que se le exige a una persona.
        VeredictoDelAnalisis veredicto = evaluador.veredicto(
                rubrica(con(DimensionDeRubrica.RIGOR, Estado.VALORADA, Confianza.BAJA)));

        assertThat(veredicto.motivo()).contains("Detallar el muestreo");
    }

    @Test
    void unaRubricaIncompletaNoAprueba() {
        // Si faltan dimensiones enteras, el análisis no cubrió la rúbrica y no
        // hay sobre qué decidir.
        ResultadoDelAnalisis parcial = new ResultadoDelAnalisis(
                "rubrica-v1", "modelo-x",
                List.of(valoracion(DimensionDeRubrica.RIGOR, Estado.VALORADA, Confianza.ALTA)));

        assertThat(evaluador.veredicto(parcial).aprueba()).isFalse();
    }

    @Test
    void laMaquinaNuncaRechaza() {
        // Peor caso posible: todo ausente y sin confianza. Ni así rechaza, que
        // es terminal y no lo deshace nadie salvo un nivel superior.
        VeredictoDelAnalisis veredicto = evaluador.veredicto(rubrica(todasIguales(
                Estado.AUSENTE, Confianza.BAJA)));

        assertThat(veredicto.aprueba()).isFalse();
        assertThat(veredicto.motivo()).doesNotContain("rechaz");
    }

    private static ResultadoDelAnalisis rubrica(List<ValoracionDeDimension> dimensiones) {
        return new ResultadoDelAnalisis("rubrica-v1", "modelo-x", dimensiones);
    }

    private static List<ValoracionDeDimension> todasIguales(Estado estado, Confianza confianza) {
        return Arrays.stream(DimensionDeRubrica.values())
                .map(dimension -> valoracion(dimension, estado, confianza))
                .toList();
    }

    /** Todas bien salvo la indicada. */
    private static List<ValoracionDeDimension> con(
            DimensionDeRubrica cual, Estado estado, Confianza confianza) {
        return Arrays.stream(DimensionDeRubrica.values())
                .map(dimension -> dimension == cual
                        ? valoracion(dimension, estado, confianza)
                        : valoracion(dimension, Estado.VALORADA, Confianza.ALTA))
                .toList();
    }

    private static ValoracionDeDimension valoracion(
            DimensionDeRubrica dimension, Estado estado, Confianza confianza) {
        return new ValoracionDeDimension(
                dimension,
                estado,
                estado == Estado.AUSENTE ? "" : "Valoración de " + dimension.clave(),
                estado == Estado.AUSENTE ? List.of() : List.of(new Hallazgo(
                        "Observación", new OrigenDelHallazgo(
                                OrigenDelHallazgo.Tipo.CAMPO_DE_FICHA, "metodologia"))),
                List.of("Detallar el muestreo"),
                confianza);
    }
}
