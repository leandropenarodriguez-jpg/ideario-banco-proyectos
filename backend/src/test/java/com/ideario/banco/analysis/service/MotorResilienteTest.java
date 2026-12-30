package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * Reintento con espera creciente y cortafuegos por encima.
 *
 * <p>Las esperas se recogen en una lista en vez de dormirse: dormir de verdad
 * haría que comprobar la espera creciente costara justo lo que la espera.
 */
class MotorResilienteTest {

    private final List<Long> esperas = new ArrayList<>();
    private final AtomicReference<Instant> ahora =
            new AtomicReference<>(Instant.parse("2026-07-28T10:00:00Z"));

    @Test
    void siLaPrimeraLlamadaFuncionaNoEsperaNiReintenta() {
        MotorFalible proveedor = new MotorFalible();
        MotorDeAnalisis motor = resiliente(proveedor, 2);

        assertThat(motor.analizar("i", "t", "{}").contenido()).isEqualTo("ok");
        assertThat(proveedor.llamadas).isEqualTo(1);
        assertThat(esperas).isEmpty();
    }

    @Test
    void unFalloPasajeroSeReintentaYElAnalisisSaleAdelante() {
        MotorFalible proveedor = new MotorFalible().fallandoLasPrimeras(1);

        assertThat(resiliente(proveedor, 2).analizar("i", "t", "{}").contenido())
                .isEqualTo("ok");
        assertThat(proveedor.llamadas).isEqualTo(2);
    }

    @Test
    void laEsperaCreceEntreIntentos() {
        MotorFalible proveedor = new MotorFalible().fallandoSiempre();

        assertThatThrownBy(() -> resiliente(proveedor, 3).analizar("i", "t", "{}"))
                .isInstanceOf(MotorNoDisponibleException.class);

        // Cada espera dobla la anterior. Reintentar al mismo ritmo contra un
        // proveedor saturado es lo único que garantiza que no se recupere.
        assertThat(esperas).containsExactly(200L, 400L, 800L);
    }

    @Test
    void seRindeTrasElNumeroAcotadoDeIntentosYNoLlamaMasVeces() {
        MotorFalible proveedor = new MotorFalible().fallandoSiempre();

        assertThatThrownBy(() -> resiliente(proveedor, 2).analizar("i", "t", "{}"))
                .isInstanceOf(MotorNoDisponibleException.class)
                .hasMessageContaining("3 intentos");

        assertThat(proveedor.llamadas).isEqualTo(3);
    }

    @Test
    void unFalloPermanenteNoSeReintenta() {
        // Una clave equivocada falla igual las veces que se repita: reintentar
        // solo alarga la espera del administrador y gasta cuota.
        MotorFalible proveedor = new MotorFalible().conFalloPermanente("Clave rechazada");

        assertThatThrownBy(() -> resiliente(proveedor, 3).analizar("i", "t", "{}"))
                .isInstanceOf(MotorNoDisponibleException.class)
                .hasMessageContaining("Clave rechazada");

        assertThat(proveedor.llamadas).isEqualTo(1);
        assertThat(esperas).isEmpty();
    }

    @Test
    void seRespetaLaEsperaQuePideElProveedor() {
        // Un 429 con Retry-After es el proveedor diciendo cuándo volver. Ignorarlo
        // y aplicar la espera propia es la forma más rápida de que corte del todo.
        MotorFalible proveedor = new MotorFalible()
                .fallandoLaPrimeraCon(new FalloTransitorioDelMotor(
                        "Demasiadas peticiones", Duration.ofSeconds(7)));

        resiliente(proveedor, 2).analizar("i", "t", "{}");

        assertThat(esperas).containsExactly(7000L);
    }

    @Test
    void trasFallosSostenidosDejaDeLlamarAlProveedor() {
        MotorFalible proveedor = new MotorFalible().fallandoSiempre();
        MotorDeAnalisis motor = resiliente(proveedor, 1);

        // Dos análisis, dos intentos cada uno: cuatro fallos seguidos abren el
        // cortafuegos, que está puesto en tres.
        intentarYFallar(motor);
        intentarYFallar(motor);
        int llamadasAntes = proveedor.llamadas;

        assertThatThrownBy(() -> motor.analizar("i", "t", "{}"))
                .isInstanceOf(MotorNoDisponibleException.class)
                .hasMessageContaining("cortafuegos");

        assertThat(proveedor.llamadas)
                .as("con el cortafuegos abierto no se llama al proveedor")
                .isEqualTo(llamadasAntes);
        assertThat(motor.estaDisponible()).isFalse();
        assertThat(motor.motivoDeIndisponibilidad()).contains("cortafuegos");
    }

    @Test
    void pasadoElDescansoVuelveAAnalizarSiElProveedorSeRecupero() {
        MotorFalible proveedor = new MotorFalible().fallandoLasPrimeras(3);
        MotorDeAnalisis motor = resiliente(proveedor, 1);

        intentarYFallar(motor);
        intentarYFallar(motor);
        assertThat(motor.estaDisponible()).isFalse();

        ahora.set(ahora.get().plus(Duration.ofMinutes(5)));

        assertThat(motor.analizar("i", "t", "{}").contenido()).isEqualTo("ok");
        assertThat(motor.estaDisponible()).isTrue();
    }

    @Test
    void unMotorApagadoNoSeConsideraDisponibleAunqueElCortafuegosEsteCerrado() {
        MotorFalible proveedor = new MotorFalible();
        proveedor.disponible = false;
        proveedor.motivo = "Falta la clave";

        MotorDeAnalisis motor = resiliente(proveedor, 2);

        assertThat(motor.estaDisponible()).isFalse();
        assertThat(motor.motivoDeIndisponibilidad()).isEqualTo("Falta la clave");
    }

    private static void intentarYFallar(MotorDeAnalisis motor) {
        assertThatThrownBy(() -> motor.analizar("i", "t", "{}"))
                .isInstanceOf(MotorNoDisponibleException.class);
    }

    private MotorResiliente resiliente(MotorDeAnalisis proveedor, int maxReintentos) {
        return new MotorResiliente(
                proveedor,
                new Cortafuegos(3, Duration.ofMinutes(5), ahora::get),
                maxReintentos,
                Duration.ofMillis(100),
                esperas::add,
                () -> 0.0);
    }

    /** Proveedor de mentira al que se le dicta cuándo y cómo falla. */
    private static final class MotorFalible implements MotorDeAnalisis {

        private int llamadas;
        private int fallosPendientes;
        private boolean fallaSiempre;
        private RuntimeException falloConcreto;
        private MotorNoDisponibleException falloPermanente;
        private boolean disponible = true;
        private String motivo = "";

        MotorFalible fallandoLasPrimeras(int cuantas) {
            this.fallosPendientes = cuantas;
            return this;
        }

        MotorFalible fallandoSiempre() {
            this.fallaSiempre = true;
            return this;
        }

        MotorFalible fallandoLaPrimeraCon(RuntimeException fallo) {
            this.falloConcreto = fallo;
            return this;
        }

        MotorFalible conFalloPermanente(String mensaje) {
            this.falloPermanente = new MotorNoDisponibleException(mensaje);
            return this;
        }

        @Override
        public boolean estaDisponible() {
            return disponible;
        }

        @Override
        public String motivoDeIndisponibilidad() {
            return motivo;
        }

        @Override
        public RespuestaDelMotor analizar(String instruccion, String insumo, String esquema) {
            llamadas++;
            if (falloPermanente != null) {
                throw falloPermanente;
            }
            if (falloConcreto != null) {
                RuntimeException fallo = falloConcreto;
                falloConcreto = null;
                throw fallo;
            }
            if (fallaSiempre || fallosPendientes-- > 0) {
                throw new FalloTransitorioDelMotor("El proveedor no respondió");
            }
            return new RespuestaDelMotor("ok", "modelo-x", 10, 5, 1L);
        }
    }
}
