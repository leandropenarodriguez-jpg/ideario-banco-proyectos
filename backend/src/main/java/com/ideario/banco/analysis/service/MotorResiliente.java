package com.ideario.banco.analysis.service;

import java.time.Duration;
import java.util.function.DoubleSupplier;
import java.util.function.LongConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Envuelve al proveedor con reintento de espera creciente y cortafuegos.
 *
 * <p>Va aparte del adaptador a propósito: aquel sabe hablar un protocolo y este
 * sabe cuándo insistir. Mezclarlos obligaría a reimplementar la política de
 * reintento en cada proveedor nuevo, que es justo lo que el puerto evita.
 *
 * <p>Solo se reintenta el {@link FalloTransitorioDelMotor}. Una clave rechazada
 * o una petición mal formada fallarán igual las veces que se repitan: insistir
 * ahí solo alarga la espera del administrador y gasta cuota.
 *
 * <p>La espera dobla en cada intento porque reintentar al mismo ritmo contra un
 * proveedor saturado es lo único que garantiza que no se recupere. Se le suma un
 * desajuste aleatorio para que varios análisis simultáneos no vuelvan todos en
 * el mismo instante, que reproduciría la avalancha que se quiere evitar.
 */
public class MotorResiliente implements MotorDeAnalisis {

    private static final Logger LOGGER = LoggerFactory.getLogger(MotorResiliente.class);

    /** Tope de la espera propia: doblar sin freno acabaría en esperas absurdas. */
    private static final long TOPE_DE_ESPERA_MS = 30_000L;

    /**
     * Tope de la espera que pide el proveedor. Se le hace caso, pero no hasta el
     * punto de dejar un hilo de análisis parado media hora porque una cabecera
     * lo dijo.
     */
    private static final long TOPE_DE_ESPERA_SUGERIDA_MS = 60_000L;

    private final MotorDeAnalisis delegado;
    private final Cortafuegos cortafuegos;
    private final int maxReintentos;
    private final Duration esperaBase;
    private final LongConsumer espera;
    private final DoubleSupplier desajuste;

    public MotorResiliente(
            MotorDeAnalisis delegado,
            Cortafuegos cortafuegos,
            int maxReintentos,
            Duration esperaBase,
            LongConsumer espera,
            DoubleSupplier desajuste) {
        this.delegado = delegado;
        this.cortafuegos = cortafuegos;
        this.maxReintentos = maxReintentos;
        this.esperaBase = esperaBase;
        this.espera = espera;
        this.desajuste = desajuste;
    }

    @Override
    public boolean estaDisponible() {
        return delegado.estaDisponible() && !cortafuegos.estaAbierto();
    }

    @Override
    public String motivoDeIndisponibilidad() {
        if (!delegado.estaDisponible()) {
            return delegado.motivoDeIndisponibilidad();
        }
        return cortafuegos.motivo();
    }

    @Override
    public RespuestaDelMotor analizar(String instruccion, String insumo, String esquemaJson) {
        FalloTransitorioDelMotor ultimoFallo = null;

        for (int intento = 0; intento <= maxReintentos; intento++) {
            if (!cortafuegos.permitePasar()) {
                throw new MotorNoDisponibleException(cortafuegos.motivo());
            }

            try {
                RespuestaDelMotor respuesta = delegado.analizar(instruccion, insumo, esquemaJson);
                cortafuegos.registrarExito();
                return respuesta;

            } catch (FalloTransitorioDelMotor pasajero) {
                cortafuegos.registrarFallo();
                ultimoFallo = pasajero;
                LOGGER.warn("El proveedor de análisis falló en el intento {} de {}",
                        intento + 1, maxReintentos + 1);

            } catch (MotorNoDisponibleException permanente) {
                // Cuenta para el cortafuegos —una clave equivocada falla en todas
                // las llamadas— pero no se reintenta.
                cortafuegos.registrarFallo();
                throw permanente;
            } catch (RuntimeException inesperado) {
                // Si el cortafuegos estaba en prueba, no registrar el fallo lo
                // dejaría atascado en EN_PRUEBA de forma permanente.
                cortafuegos.registrarFallo();
                throw inesperado;
            }

            if (intento < maxReintentos) {
                esperar(retardoTras(intento, ultimoFallo));
            }
        }

        throw new MotorNoDisponibleException(
                "El proveedor de análisis no respondió tras " + (maxReintentos + 1)
                        + " intentos: " + ultimoFallo.getMessage());
    }

    /**
     * Lo que pida el proveedor manda sobre la espera propia: un 429 con
     * {@code Retry-After} es él diciendo cuándo volver, e ignorarlo es la forma
     * más rápida de que corte del todo.
     */
    private long retardoTras(int intento, FalloTransitorioDelMotor fallo) {
        return fallo.esperaSugerida()
                .map(sugerida -> Math.min(sugerida.toMillis(), TOPE_DE_ESPERA_SUGERIDA_MS))
                .orElseGet(() -> esperaPropiaTras(intento));
    }

    private long esperaPropiaTras(int intento) {
        long base = esperaBase.toMillis();
        // El desplazamiento se acota antes de aplicarlo: sin el tope, un
        // maxReintentos mal configurado desbordaría el long.
        long creciente = base << Math.min(intento + 1, 20);
        // El desajuste se suma sobre la base y no sobre el retardo, para que la
        // espera siga creciendo de forma estricta entre intentos.
        long conDesajuste = creciente + (long) (desajuste.getAsDouble() * base);
        return Math.min(conDesajuste, TOPE_DE_ESPERA_MS);
    }

    private void esperar(long milisegundos) {
        espera.accept(milisegundos);
    }

    /**
     * Cablea el motor con la política de producción: dormir de verdad y un
     * desajuste aleatorio.
     */
    public static MotorResiliente deProduccion(
            MotorDeAnalisis delegado, int maxReintentos, Duration esperaBase,
            int fallosParaAbrir, Duration descansoDelCortafuegos) {

        return new MotorResiliente(
                delegado,
                new Cortafuegos(fallosParaAbrir, descansoDelCortafuegos),
                maxReintentos,
                esperaBase,
                MotorResiliente::dormir,
                () -> java.util.concurrent.ThreadLocalRandom.current().nextDouble());
    }

    /**
     * La interrupción se respeta y se propaga: el análisis corre en un hilo que
     * puede estar apagándose, y tragarse la interrupción lo dejaría esperando a
     * un proveedor que ya no le importa a nadie.
     */
    private static void dormir(long milisegundos) {
        try {
            Thread.sleep(milisegundos);
        } catch (InterruptedException interrumpido) {
            Thread.currentThread().interrupt();
            throw new MotorNoDisponibleException("El análisis se interrumpió mientras esperaba");
        }
    }
}
