package com.ideario.banco.quality.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import com.ideario.banco.shared.error.ValidationError;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompletitudFichaDeterministaTest {

    private final CompletitudFichaDeterminista capacidad =
            new CompletitudFichaDeterminista();

    @Test
    void unaFichaCompletaNoProduceHallazgos() {
        assertThat(capacidad.capacidad()).isEqualTo(Capacidad.COMPLETITUD_FICHA);
        assertThat(capacidad.revisar(ProyectoParaRevisionTestFactory.proyecto(
                1L, List.of(), List.of())))
                .isEmpty();
    }

    @Test
    void transformaSinAlterarLosCamposNiMensajesDeLaValidacionDeEnvio() {
        List<ValidationError> faltantes = List.of(
                new ValidationError("titulo", "El título es obligatorio"),
                new ValidationError(
                        "documentoPrincipal",
                        "Se exige adjuntar al menos el documento principal"));

        assertThat(capacidad.revisar(ProyectoParaRevisionTestFactory.proyecto(
                1L, faltantes, List.of())))
                .containsExactly(
                        Hallazgo.de(
                                new ElementoRevisado(
                                        TipoDeElementoRevisado.CAMPO,
                                        "titulo",
                                        "titulo"),
                                GravedadDelHallazgo.IMPIDE_ENVIAR,
                                "El título es obligatorio"),
                        Hallazgo.de(
                                new ElementoRevisado(
                                        TipoDeElementoRevisado.CAMPO,
                                        "documentoPrincipal",
                                        "documentoPrincipal"),
                                GravedadDelHallazgo.IMPIDE_ENVIAR,
                                "Se exige adjuntar al menos el documento principal"));
    }
}
