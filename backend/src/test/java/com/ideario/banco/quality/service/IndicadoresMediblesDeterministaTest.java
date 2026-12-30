package com.ideario.banco.quality.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class IndicadoresMediblesDeterministaTest {

    private final IndicadoresMediblesDeterminista revision =
            new IndicadoresMediblesDeterminista();

    @Test
    void unIndicadorDeProductoCompletoEsSanoYElDeGestionNoSeEvaluaComoProducto() {
        ProyectoParaRevision.Cadena cadena = cadenaConIndicadores(List.of(
                indicadorDeProducto(0, "Personas atendidas", "personas",
                        BigDecimal.ZERO, BigDecimal.TEN),
                new ProyectoParaRevision.Indicador(
                        1,
                        ProyectoParaRevision.TipoDeIndicador.GESTION,
                        "Sesiones ejecutadas",
                        null,
                        0,
                        null,
                        null,
                        null)));

        assertThat(revision.revisar(proyecto(cadena))).isEmpty();
    }

    @Test
    void unIndicadorDeProductoSinCamposMediblesRecibeTresAccionesExactas() {
        ProyectoParaRevision.Cadena cadena = cadenaConIndicadores(List.of(
                indicadorDeProducto(0, "Personas atendidas", " ", null, null)));

        List<Hallazgo> hallazgos = revision.revisar(proyecto(cadena));

        assertThat(hallazgos)
                .hasSize(3)
                .allMatch(hallazgo -> hallazgo.elemento().tipo()
                        == TipoDeElementoRevisado.INDICADOR)
                .allMatch(hallazgo -> hallazgo.elemento().identificador().equals("0"))
                .allMatch(hallazgo -> hallazgo.gravedad()
                        == GravedadDelHallazgo.CONVIENE_CORREGIR);
        assertThat(hallazgos)
                .extracting(Hallazgo::queHacer)
                .anyMatch(accion -> accion.contains("unidad"))
                .anyMatch(accion -> accion.contains("valor inicial"))
                .anyMatch(accion -> accion.contains("debe alcanzar"));
    }

    @Test
    void unIndicadorDeGestionNoSustituyeAlIndicadorDelProducto() {
        ProyectoParaRevision.Cadena cadena = cadenaConIndicadores(List.of(
                new ProyectoParaRevision.Indicador(
                        0,
                        ProyectoParaRevision.TipoDeIndicador.GESTION,
                        "Sesiones ejecutadas",
                        null,
                        0,
                        "sesiones",
                        BigDecimal.ZERO,
                        BigDecimal.ONE)));

        assertThat(revision.revisar(proyecto(cadena)))
                .singleElement()
                .satisfies(hallazgo -> {
                    assertThat(hallazgo.elemento().tipo())
                            .isEqualTo(TipoDeElementoRevisado.PRODUCTO);
                    assertThat(hallazgo.elemento().identificador()).isEqualTo("0");
                    assertThat(hallazgo.queHacer()).contains("indicador de producto");
                });
    }

    @Test
    void unaCadenaHistoricaNoRepiteElAvisoQueYaDaLaRevisionDeCadena() {
        ProyectoParaRevision.Cadena cadena = new ProyectoParaRevision.Cadena(
                false,
                List.of(),
                List.of(),
                List.of(new ProyectoParaRevision.Producto(0, "Servicio", null)),
                List.of(),
                List.of());

        assertThat(revision.revisar(proyecto(cadena))).isEmpty();
    }

    private static ProyectoParaRevision.Cadena cadenaConIndicadores(
            List<ProyectoParaRevision.Indicador> indicadores) {
        return new ProyectoParaRevision.Cadena(
                true,
                List.of(new ProyectoParaRevision.Causa(0, "Baja cobertura", null)),
                List.of(new ProyectoParaRevision.Objetivo(0, "Ampliar cobertura", 0)),
                List.of(new ProyectoParaRevision.Producto(0, "Servicio ampliado", 0)),
                List.of(new ProyectoParaRevision.Actividad(0, "Abrir servicio", 0)),
                indicadores);
    }

    private static ProyectoParaRevision.Indicador indicadorDeProducto(
            int indice,
            String nombre,
            String unidad,
            BigDecimal lineaBase,
            BigDecimal meta) {
        return new ProyectoParaRevision.Indicador(
                indice,
                ProyectoParaRevision.TipoDeIndicador.PRODUCTO,
                nombre,
                0,
                null,
                unidad,
                lineaBase,
                meta);
    }

    private static ProyectoParaRevision proyecto(ProyectoParaRevision.Cadena cadena) {
        return new ProyectoParaRevision(
                7L,
                9L,
                "PRY-2026-0007",
                "Proyecto revisado",
                null,
                List.of(),
                cadena,
                List.of(),
                List.of());
    }
}
