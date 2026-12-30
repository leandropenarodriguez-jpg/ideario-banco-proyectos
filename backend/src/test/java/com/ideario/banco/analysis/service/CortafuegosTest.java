package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * El cortafuegos deja de llamar al proveedor cuando falla de forma sostenida.
 *
 * <p>El reloj se inyecta: una prueba que comprueba un descanso de cinco minutos
 * durmiendo cinco minutos no es una prueba, es una espera.
 */
class CortafuegosTest {

    private static final Instant ARRANQUE = Instant.parse("2026-07-28T10:00:00Z");

    private final AtomicReference<Instant> ahora = new AtomicReference<>(ARRANQUE);

    @Test
    void cerradoDejaPasar() {
        assertThat(cortafuegos(3, Duration.ofMinutes(5)).permitePasar()).isTrue();
    }

    @Test
    void unosPocosFallosNoLoAbren() {
        Cortafuegos cortafuegos = cortafuegos(3, Duration.ofMinutes(5));

        cortafuegos.registrarFallo();
        cortafuegos.registrarFallo();

        assertThat(cortafuegos.permitePasar()).isTrue();
        assertThat(cortafuegos.estaAbierto()).isFalse();
    }

    @Test
    void alAlcanzarElUmbralDejaDeLlamarAlProveedor() {
        Cortafuegos cortafuegos = cortafuegos(3, Duration.ofMinutes(5));

        fallar(cortafuegos, 3);

        assertThat(cortafuegos.estaAbierto()).isTrue();
        assertThat(cortafuegos.permitePasar()).isFalse();
        assertThat(cortafuegos.motivo()).contains("3 fallos");
    }

    @Test
    void unExitoBorraLaCuentaDeFallos() {
        // Dos fallos y un acierto no son «casi tres fallos»: lo que abre el
        // cortafuegos es el fallo sostenido, no el acumulado de toda la vida.
        Cortafuegos cortafuegos = cortafuegos(3, Duration.ofMinutes(5));

        cortafuegos.registrarFallo();
        cortafuegos.registrarFallo();
        cortafuegos.registrarExito();
        cortafuegos.registrarFallo();
        cortafuegos.registrarFallo();

        assertThat(cortafuegos.estaAbierto()).isFalse();
    }

    @Test
    void duranteElDescansoNoDejaPasarNiUnaLlamada() {
        Cortafuegos cortafuegos = cortafuegos(2, Duration.ofMinutes(5));
        fallar(cortafuegos, 2);

        avanzar(Duration.ofMinutes(4));

        assertThat(cortafuegos.permitePasar()).isFalse();
    }

    @Test
    void pasadoElDescansoDejaPasarUnaSolaLlamadaDePrueba() {
        Cortafuegos cortafuegos = cortafuegos(2, Duration.ofMinutes(5));
        fallar(cortafuegos, 2);

        avanzar(Duration.ofMinutes(5));

        assertThat(cortafuegos.permitePasar()).isTrue();
        // La segunda no: mientras la de prueba no se resuelva, sigue sin haber
        // motivo para creer que el proveedor volvió.
        assertThat(cortafuegos.permitePasar()).isFalse();
    }

    @Test
    void siLaLlamadaDePruebaFallaVuelveAAbrirseSinEsperarAlUmbral() {
        Cortafuegos cortafuegos = cortafuegos(2, Duration.ofMinutes(5));
        fallar(cortafuegos, 2);
        avanzar(Duration.ofMinutes(5));

        cortafuegos.permitePasar();
        cortafuegos.registrarFallo();

        assertThat(cortafuegos.estaAbierto()).isTrue();
        assertThat(cortafuegos.permitePasar()).isFalse();

        // Y el descanso se cuenta de nuevo desde ahora, no desde la primera vez.
        avanzar(Duration.ofMinutes(4));
        assertThat(cortafuegos.permitePasar()).isFalse();
    }

    @Test
    void siLaLlamadaDePruebaFuncionaVuelveAOperarConNormalidad() {
        Cortafuegos cortafuegos = cortafuegos(2, Duration.ofMinutes(5));
        fallar(cortafuegos, 2);
        avanzar(Duration.ofMinutes(5));

        cortafuegos.permitePasar();
        cortafuegos.registrarExito();

        assertThat(cortafuegos.estaAbierto()).isFalse();
        assertThat(cortafuegos.permitePasar()).isTrue();
        assertThat(cortafuegos.permitePasar()).isTrue();
    }

    @Test
    void elMotivoDiceCuandoVuelveAIntentarlo() {
        Cortafuegos cortafuegos = cortafuegos(2, Duration.ofMinutes(5));
        fallar(cortafuegos, 2);

        assertThat(cortafuegos.motivo())
                .contains("cortafuegos")
                .contains("5 minutos");
    }

    private Cortafuegos cortafuegos(int fallos, Duration descanso) {
        return new Cortafuegos(fallos, descanso, ahora::get);
    }

    private void avanzar(Duration cuanto) {
        ahora.set(ahora.get().plus(cuanto));
    }

    private static void fallar(Cortafuegos cortafuegos, int veces) {
        for (int i = 0; i < veces; i++) {
            cortafuegos.registrarFallo();
        }
    }
}
