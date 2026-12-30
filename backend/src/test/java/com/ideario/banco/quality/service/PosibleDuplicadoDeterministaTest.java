package com.ideario.banco.quality.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import java.util.List;
import org.junit.jupiter.api.Test;

class PosibleDuplicadoDeterministaTest {

    private final PosibleDuplicadoDeterminista capacidad =
            new PosibleDuplicadoDeterminista();

    @Test
    void unaFichaSinCandidatosPublicosEstaSana() {
        assertThat(capacidad.capacidad()).isEqualTo(Capacidad.POSIBLE_DUPLICADO);
        assertThat(capacidad.revisar(proyecto("Agua segura para comunidades", List.of())))
                .isEmpty();
    }

    @Test
    void unTituloPublicadoIgualProduceUnHallazgoInformativoYAccionable() {
        var publicado = new ProyectoParaRevision.ProyectoPublicado(
                "PRY-2026-0042",
                "Agua segura para comunidades",
                "/repositorio/PRY-2026-0042",
                100);

        var hallazgos = capacidad.revisar(proyecto(
                "Agua segura para comunidades", List.of(publicado)));

        assertThat(hallazgos).singleElement().satisfies(hallazgo -> {
            assertThat(hallazgo.gravedad()).isEqualTo(GravedadDelHallazgo.INFORMATIVO);
            assertThat(hallazgo.elemento().identificador()).isEqualTo("PRY-2026-0042");
            assertThat(hallazgo.porcentajeParecido()).isEqualTo(100);
            assertThat(hallazgo.enlace()).isEqualTo("/repositorio/PRY-2026-0042");
            assertThat(hallazgo.queHacer())
                    .contains("Compara")
                    .contains("no determina que sean el mismo proyecto");
        });
    }

    @Test
    void conservaElPorcentajeDeterministaDeLaFotografia() {
        var publicado = new ProyectoParaRevision.ProyectoPublicado(
                "PRY-2026-0043",
                "Agua y alimentación",
                "/repositorio/PRY-2026-0043",
                50);

        assertThat(capacidad.revisar(proyecto(
                "Energía, energía y AGUA", List.of(publicado))))
                .singleElement()
                .extracting(hallazgo -> hallazgo.porcentajeParecido())
                .isEqualTo(50);
    }

    @Test
    void limitaYOrdenaLosHallazgosPorParecido() {
        List<ProyectoParaRevision.ProyectoPublicado> comparables =
                java.util.stream.IntStream.rangeClosed(1, 12)
                        .mapToObj(numero -> new ProyectoParaRevision.ProyectoPublicado(
                                "PRY-2026-%04d".formatted(numero),
                                numero == 12
                                        ? "Agua segura para comunidades"
                                        : "Agua segura para zona " + numero,
                                "/repositorio/PRY-2026-%04d".formatted(numero),
                                numero == 12 ? 100 : 70 - numero))
                        .toList();

        var hallazgos = capacidad.revisar(proyecto(
                "Agua segura para comunidades", comparables));

        assertThat(hallazgos).hasSize(10);
        assertThat(hallazgos.getFirst().porcentajeParecido()).isEqualTo(100);
        assertThat(hallazgos.getFirst().elemento().identificador())
                .isEqualTo("PRY-2026-0012");
    }

    private static ProyectoParaRevision proyecto(
            String titulo, List<ProyectoParaRevision.ProyectoPublicado> comparables) {
        return new ProyectoParaRevision(
                1L,
                2L,
                "PRY-2026-0001",
                titulo,
                47001L,
                List.of(),
                new ProyectoParaRevision.Cadena(
                        true, List.of(), List.of(), List.of(), List.of(), List.of()),
                List.of(),
                comparables);
    }
}
