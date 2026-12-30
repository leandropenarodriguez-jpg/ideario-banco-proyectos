package com.ideario.banco.quality.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RevisorDeterministaTest {

    @Test
    void descubreExtensionesFiltraPermisosYAcomodaElTopeSinOcultarlo() {
        RevisorDeterminista revisor = new RevisorDeterminista(List.of(
                capacidad(Capacidad.CADENA_DE_VALOR, 80),
                capacidad(Capacidad.COMPLETITUD_FICHA, 80),
                capacidad(Capacidad.POSIBLE_DUPLICADO, 3)));

        var resultado = revisor.revisar(
                ProyectoParaRevisionTestFactory.proyecto(null, List.of(), List.of()),
                List.of(Capacidad.COMPLETITUD_FICHA, Capacidad.CADENA_DE_VALOR));

        assertThat(revisor.capacidadesRegistradas()).containsExactly(
                Capacidad.COMPLETITUD_FICHA,
                Capacidad.CADENA_DE_VALOR,
                Capacidad.POSIBLE_DUPLICADO);
        assertThat(resultado.totalHallazgos()).isEqualTo(160);
        assertThat(resultado.truncado()).isTrue();
        assertThat(resultado.capacidades()).hasSize(2);
        assertThat(resultado.capacidades().get(0).hallazgos()).hasSize(80);
        assertThat(resultado.capacidades().get(1).hallazgos()).hasSize(20);
        assertThat(resultado.capacidades().get(1).totalHallazgos()).isEqualTo(80);
    }

    @Test
    void dosImplementacionesDeLaMismaCapacidadHacenFallarElArranque() {
        assertThatThrownBy(() -> new RevisorDeterminista(List.of(
                capacidad(Capacidad.COMPLETITUD_FICHA, 0),
                capacidad(Capacidad.COMPLETITUD_FICHA, 0))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("completitud_ficha");
    }

    private static CapacidadDeterminista capacidad(Capacidad capacidad, int hallazgos) {
        return new CapacidadDeterminista() {
            @Override
            public Capacidad capacidad() {
                return capacidad;
            }

            @Override
            public List<Hallazgo> revisar(ProyectoParaRevision proyecto) {
                return IntStream.range(0, hallazgos)
                        .mapToObj(indice -> Hallazgo.de(
                                new ElementoRevisado(
                                        TipoDeElementoRevisado.CAMPO,
                                        "campo-" + indice,
                                        "Campo " + indice),
                                GravedadDelHallazgo.INFORMATIVO,
                                "Revisa este campo antes de continuar."))
                        .toList();
            }
        };
    }
}
