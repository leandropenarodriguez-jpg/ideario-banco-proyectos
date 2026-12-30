package com.ideario.banco.quality.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.util.List;
import org.junit.jupiter.api.Test;

class CadenaDeValorDeterministaTest {

    private final CadenaDeValorDeterminista revision = new CadenaDeValorDeterminista();

    @Test
    void unaCadenaCoherenteNoProduceHallazgos() {
        assertThat(revision.revisar(proyecto(cadenaSana()))).isEmpty();
    }

    @Test
    void unProductoConUnaSolaActividadRecibeExactamenteElAvisoQueCorresponde() {
        ProyectoParaRevision.Cadena cadena = new ProyectoParaRevision.Cadena(
                true,
                List.of(new ProyectoParaRevision.Causa(0, "Baja cobertura", null)),
                List.of(new ProyectoParaRevision.Objetivo(
                        0, "Ampliar la cobertura", 0)),
                List.of(new ProyectoParaRevision.Producto(
                        0, "Servicio ampliado", 0)),
                List.of(new ProyectoParaRevision.Actividad(
                        0, "Adecuar la sede", 0)),
                List.of());

        List<Hallazgo> hallazgos = revision.revisar(proyecto(cadena));

        assertThat(hallazgos).singleElement().satisfies(hallazgo -> {
            assertThat(hallazgo.elemento().tipo())
                    .isEqualTo(TipoDeElementoRevisado.PRODUCTO);
            assertThat(hallazgo.elemento().identificador()).isEqualTo("0");
            assertThat(hallazgo.queHacer()).contains("al menos dos actividades");
            assertThat(hallazgo.gravedad())
                    .isEqualTo(GravedadDelHallazgo.CONVIENE_CORREGIR);
        });
    }

    @Test
    void cadaRelacionRotaSenalaElElementoConcretoSinBloquearElEnvio() {
        ProyectoParaRevision.Cadena cadena = new ProyectoParaRevision.Cadena(
                true,
                List.of(
                        new ProyectoParaRevision.Causa(0, "Baja cobertura", null),
                        new ProyectoParaRevision.Causa(1, "Pocos equipos", null)),
                List.of(
                        new ProyectoParaRevision.Objetivo(0, "Ampliar cobertura", 0),
                        new ProyectoParaRevision.Objetivo(1, "Dotar equipos", 0)),
                List.of(
                        new ProyectoParaRevision.Producto(0, "Servicio ampliado", 0),
                        new ProyectoParaRevision.Producto(1, "Producto suelto", 999)),
                List.of(
                        new ProyectoParaRevision.Actividad(0, "Adecuar sede", 0),
                        new ProyectoParaRevision.Actividad(1, "Comprar equipos", 1),
                        new ProyectoParaRevision.Actividad(2, "Instalar equipos", 1)),
                List.of());

        List<Hallazgo> hallazgos = revision.revisar(proyecto(cadena));

        assertThat(hallazgos)
                .hasSize(4)
                .allMatch(hallazgo -> hallazgo.gravedad()
                        == GravedadDelHallazgo.CONVIENE_CORREGIR);
        assertThat(hallazgos)
                .extracting(hallazgo -> hallazgo.elemento().tipo() + ":"
                        + hallazgo.elemento().identificador())
                .containsExactly(
                        "OBJETIVO:1",
                        "PRODUCTO:0",
                        "PRODUCTO:1",
                        "CAUSA:1");
    }

    @Test
    void unaCausaDirectaExigeExactamenteUnObjetivo() {
        ProyectoParaRevision.Cadena cadena = new ProyectoParaRevision.Cadena(
                true,
                List.of(new ProyectoParaRevision.Causa(0, "Baja cobertura", null)),
                List.of(
                        new ProyectoParaRevision.Objetivo(0, "Ampliar cobertura", 0),
                        new ProyectoParaRevision.Objetivo(1, "Formar promotores", 0)),
                List.of(
                        new ProyectoParaRevision.Producto(0, "Servicio ampliado", 0),
                        new ProyectoParaRevision.Producto(1, "Promotores formados", 1)),
                List.of(
                        new ProyectoParaRevision.Actividad(0, "Adecuar sede", 0),
                        new ProyectoParaRevision.Actividad(1, "Abrir servicio", 0),
                        new ProyectoParaRevision.Actividad(2, "Diseñar curso", 1),
                        new ProyectoParaRevision.Actividad(3, "Dictar curso", 1)),
                List.of());

        assertThat(revision.revisar(proyecto(cadena)))
                .singleElement()
                .satisfies(hallazgo -> {
                    assertThat(hallazgo.elemento().tipo())
                            .isEqualTo(TipoDeElementoRevisado.CADENA_DE_VALOR);
                    assertThat(hallazgo.queHacer()).contains("uno por cada causa directa");
                });
    }

    @Test
    void unProyectoAnteriorAlModeloRecibeUnSoloAvisoYNoUnaAvalancha() {
        ProyectoParaRevision.Cadena datosHistoricos = new ProyectoParaRevision.Cadena(
                false,
                List.of(new ProyectoParaRevision.Causa(0, "Causa", null)),
                List.of(),
                List.of(new ProyectoParaRevision.Producto(0, "Producto", null)),
                List.of(),
                List.of());

        assertThat(revision.revisar(proyecto(datosHistoricos)))
                .singleElement()
                .satisfies(hallazgo -> {
                    assertThat(hallazgo.elemento().tipo())
                            .isEqualTo(TipoDeElementoRevisado.CADENA_DE_VALOR);
                    assertThat(hallazgo.gravedad())
                            .isEqualTo(GravedadDelHallazgo.INFORMATIVO);
                    assertThat(hallazgo.queHacer()).contains("todavía no tiene");
                });
    }

    private static ProyectoParaRevision.Cadena cadenaSana() {
        return new ProyectoParaRevision.Cadena(
                true,
                List.of(new ProyectoParaRevision.Causa(0, "Baja cobertura", null)),
                List.of(new ProyectoParaRevision.Objetivo(
                        0, "Ampliar la cobertura", 0)),
                List.of(new ProyectoParaRevision.Producto(
                        0, "Servicio ampliado", 0)),
                List.of(
                        new ProyectoParaRevision.Actividad(0, "Adecuar sede", 0),
                        new ProyectoParaRevision.Actividad(1, "Abrir servicio", 0)),
                List.of());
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
