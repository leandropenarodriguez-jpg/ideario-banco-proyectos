package com.ideario.banco.shared.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ControlDeTasaTest {

    private static final Duration VENTANA = Duration.ofMinutes(5);
    private static final Instant AHORA = Instant.parse("2026-07-25T12:00:00Z");

    @Test
    void permiteHastaElMaximoYBloqueaElSiguiente() {
        ControlDeTasa control = new ControlDeTasa(3, VENTANA);

        assertThat(control.permite("10.0.0.1", AHORA)).isTrue();
        assertThat(control.permite("10.0.0.1", AHORA)).isTrue();
        assertThat(control.permite("10.0.0.1", AHORA)).isTrue();
        assertThat(control.permite("10.0.0.1", AHORA)).isFalse();
    }

    @Test
    void elLimiteEsPorClaveYNoAfectaAOtrasDirecciones() {
        ControlDeTasa control = new ControlDeTasa(1, VENTANA);

        assertThat(control.permite("10.0.0.1", AHORA)).isTrue();
        assertThat(control.permite("10.0.0.1", AHORA)).isFalse();
        assertThat(control.permite("10.0.0.2", AHORA)).isTrue();
    }

    @Test
    void alVencerLaVentanaVuelveAPermitir() {
        ControlDeTasa control = new ControlDeTasa(1, VENTANA);
        control.permite("10.0.0.1", AHORA);

        assertThat(control.permite("10.0.0.1", AHORA.plus(Duration.ofMinutes(1)))).isFalse();
        assertThat(control.permite("10.0.0.1", AHORA.plus(VENTANA))).isTrue();
    }

    @Test
    void informaCuantoFaltaParaPoderReintentar() {
        ControlDeTasa control = new ControlDeTasa(1, VENTANA);
        control.permite("10.0.0.1", AHORA);

        assertThat(control.segundosParaReintentar("10.0.0.1", AHORA.plus(Duration.ofMinutes(2))))
                .isEqualTo(180);
        assertThat(control.segundosParaReintentar("10.0.0.9", AHORA)).isZero();
    }

    /** Sin purga, el mapa crece con cada IP vista y se vuelve un vector de agotamiento de memoria. */
    @Test
    void purgaLasVentanasVencidasParaNoCrecerSinLimite() {
        ControlDeTasa control = new ControlDeTasa(1, VENTANA);
        for (int direccion = 0; direccion < 100; direccion++) {
            control.permite("10.0.0." + direccion, AHORA);
        }

        assertThat(control.segundosParaReintentar("10.0.0.5", AHORA.plus(VENTANA))).isZero();
        assertThat(control.permite("10.0.0.5", AHORA.plus(VENTANA))).isTrue();
    }

    @Test
    void rechazaClavesNuevasCuandoAlcanzaElTopeDeMemoriaHastaQueVenzan() {
        ControlDeTasa control = new ControlDeTasa(5, VENTANA, 2);

        assertThat(control.permite("10.0.0.1", AHORA)).isTrue();
        assertThat(control.permite("10.0.0.2", AHORA)).isTrue();
        assertThat(control.permite("10.0.0.3", AHORA)).isFalse();
        assertThat(control.segundosParaReintentar("10.0.0.3", AHORA)).isPositive();

        // Pasada la ventana, la purga libera espacio y la nueva clave entra.
        assertThat(control.permite("10.0.0.3", AHORA.plus(VENTANA))).isTrue();
    }
}
