package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Confianza;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Hallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.OrigenDelHallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.OrigenDelHallazgo.Tipo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * El análisis no inventa.
 *
 * <p>Validar el esquema garantiza la forma pero no los valores: un modelo puede
 * emitir JSON impecable con contenido que no está en ninguna parte del insumo.
 * Esto comprueba que lo que no se puede rastrear no sobrevive.
 */
class VerificadorDeCitasTest {

    /** Lo que el insumo contiene de verdad. */
    private static final Set<String> CAMPOS = Set.of("metodologia", "objetivoGeneral");
    private static final int BLOQUES = 3;

    private final VerificadorDeCitas verificador = new VerificadorDeCitas();

    @Test
    void unHallazgoQueCitaUnCampoRealSeConserva() {
        ResultadoDelAnalisis resultado = conHallazgos(
                new Hallazgo("La metodología no indica muestreo",
                        new OrigenDelHallazgo(Tipo.CAMPO_DE_FICHA, "metodologia")));

        ResultadoDelAnalisis verificado = verificador.verificar(resultado, CAMPOS, BLOQUES);

        assertThat(verificado.dimensiones().getFirst().hallazgos()).hasSize(1);
    }

    @Test
    void unHallazgoQueCitaUnCampoInexistenteSeDescarta() {
        ResultadoDelAnalisis resultado = conHallazgos(
                new Hallazgo("El presupuesto es insuficiente",
                        new OrigenDelHallazgo(Tipo.CAMPO_DE_FICHA, "presupuesto")));

        ResultadoDelAnalisis verificado = verificador.verificar(resultado, CAMPOS, BLOQUES);

        assertThat(verificado.dimensiones().getFirst().hallazgos()).isEmpty();
    }

    @Test
    void unHallazgoQueCitaUnBloqueFueraDeRangoSeDescarta() {
        ResultadoDelAnalisis resultado = conHallazgos(
                new Hallazgo("El cronograma se solapa",
                        new OrigenDelHallazgo(Tipo.BLOQUE_DE_TEXTO, "7")));

        ResultadoDelAnalisis verificado = verificador.verificar(resultado, CAMPOS, BLOQUES);

        assertThat(verificado.dimensiones().getFirst().hallazgos()).isEmpty();
    }

    @Test
    void unHallazgoQueCitaUnBloqueRealSeConserva() {
        ResultadoDelAnalisis resultado = conHallazgos(
                new Hallazgo("El documento describe el muestreo",
                        new OrigenDelHallazgo(Tipo.BLOQUE_DE_TEXTO, "2")));

        ResultadoDelAnalisis verificado = verificador.verificar(resultado, CAMPOS, BLOQUES);

        assertThat(verificado.dimensiones().getFirst().hallazgos()).hasSize(1);
    }

    @Test
    void unaDimensionQueSeQuedaSinHallazgosPasaAAusente() {
        // Si todo lo que la sostenía era inventado, la dimensión no está
        // valorada: decir que sí lo está sería heredar la invención.
        ResultadoDelAnalisis resultado = conHallazgos(
                new Hallazgo("Afirmación sin respaldo",
                        new OrigenDelHallazgo(Tipo.CAMPO_DE_FICHA, "inventado")));

        ResultadoDelAnalisis verificado = verificador.verificar(resultado, CAMPOS, BLOQUES);
        ValoracionDeDimension dimension = verificado.dimensiones().getFirst();

        assertThat(dimension.estado()).isEqualTo(Estado.AUSENTE);
        assertThat(dimension.valoracion()).isEmpty();
    }

    @Test
    void unaDimensionYaAusenteSeRespetaSinTocarla() {
        ResultadoDelAnalisis resultado = new ResultadoDelAnalisis("rubrica-v1", "modelo-prueba",
                List.of(new ValoracionDeDimension(
                        DimensionDeRubrica.IMPACTO, Estado.AUSENTE, "",
                        List.of(), List.of(), Confianza.BAJA)));

        ResultadoDelAnalisis verificado = verificador.verificar(resultado, CAMPOS, BLOQUES);

        assertThat(verificado.dimensiones().getFirst().estado()).isEqualTo(Estado.AUSENTE);
    }

    @Test
    void unResultadoSinLasSeisDimensionesSeRechaza() {
        // Una salida incompleta no se guarda a medias como si fuera válida.
        ResultadoDelAnalisis incompleto = conHallazgos(
                new Hallazgo("Algo", new OrigenDelHallazgo(Tipo.CAMPO_DE_FICHA, "metodologia")));

        assertThatThrownBy(() -> verificador.exigirRubricaCompleta(incompleto))
                .isInstanceOf(SalidaDelMotorInvalidaException.class)
                .hasMessageContaining("seis dimensiones");
    }

    @Test
    void unHallazgoSinOrigenSeDescarta() {
        ResultadoDelAnalisis resultado = conHallazgos(new Hallazgo("Sin cita", null));

        ResultadoDelAnalisis verificado = verificador.verificar(resultado, CAMPOS, BLOQUES);

        assertThat(verificado.dimensiones().getFirst().hallazgos()).isEmpty();
    }

    private static ResultadoDelAnalisis conHallazgos(Hallazgo... hallazgos) {
        return new ResultadoDelAnalisis("rubrica-v1", "modelo-prueba",
                List.of(new ValoracionDeDimension(
                        DimensionDeRubrica.RIGOR, Estado.VALORADA,
                        "La metodología es parcial", List.of(hallazgos),
                        List.of("Detallar el muestreo"), Confianza.MEDIA)));
    }
}
