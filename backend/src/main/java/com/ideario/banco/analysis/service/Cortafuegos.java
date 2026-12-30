package com.ideario.banco.analysis.service;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * Deja de llamar al proveedor cuando falla de forma sostenida.
 *
 * <p>Sin esto, un proveedor caído convierte cada análisis en una tanda de
 * reintentos que tarda lo que dure el tiempo máximo por llamada y acaba igual de
 * mal. Peor: si el proveedor está saturado, seguir llamando es lo único que
 * garantiza que no se recupere.
 *
 * <p>Tres situaciones y no dos. Pasado el descanso <strong>no</strong> se vuelve
 * a operar sin más: se deja pasar <em>una</em> llamada de prueba. Si funciona,
 * se opera con normalidad; si falla, se cierra otra vez de inmediato, sin
 * esperar a acumular el umbral entero. Reabrir de golpe mandaría contra un
 * proveedor todavía caído toda la cola de análisis que se hubiera acumulado.
 *
 * <p>El reloj se inyecta para poder comprobar el descanso sin esperarlo. Los
 * métodos son sincronizados porque los análisis corren en varios hilos
 * ({@code @Async}) y el contador es estado compartido.
 */
public class Cortafuegos {

    private enum Estado {
        /** Operación normal. */
        CERRADO,
        /** No se llama a nadie hasta que pase el descanso. */
        ABIERTO,
        /** Se dejó salir una llamada de prueba y se espera su resultado. */
        EN_PRUEBA
    }

    private final int fallosParaAbrir;
    private final Duration descanso;
    private final Supplier<Instant> reloj;

    private Estado estado = Estado.CERRADO;
    private int fallosSeguidos;
    private Instant reabreEn;

    public Cortafuegos(int fallosParaAbrir, Duration descanso, Supplier<Instant> reloj) {
        this.fallosParaAbrir = fallosParaAbrir;
        this.descanso = descanso;
        this.reloj = reloj;
    }

    public Cortafuegos(int fallosParaAbrir, Duration descanso) {
        this(fallosParaAbrir, descanso, Instant::now);
    }

    /**
     * Si se puede llamar al proveedor. <strong>Tiene efecto</strong>: cuando
     * concede la llamada de prueba, pasa a esperar su resultado y no concede
     * otra. Quien la llame y no llame después a {@link #registrarExito()} o
     * {@link #registrarFallo()} deja el cortafuegos atascado en prueba hasta el
     * siguiente descanso.
     */
    public synchronized boolean permitePasar() {
        if (estado == Estado.CERRADO) {
            return true;
        }
        if (estado == Estado.EN_PRUEBA) {
            return false;
        }
        if (reloj.get().isBefore(reabreEn)) {
            return false;
        }
        estado = Estado.EN_PRUEBA;
        return true;
    }

    public synchronized void registrarExito() {
        estado = Estado.CERRADO;
        fallosSeguidos = 0;
        reabreEn = null;
    }

    public synchronized void registrarFallo() {
        // Un fallo de la llamada de prueba abre otra vez sin más trámite: ya se
        // sabía que el proveedor estaba mal y acaba de confirmarlo.
        if (estado == Estado.EN_PRUEBA) {
            abrir();
            return;
        }
        fallosSeguidos++;
        if (fallosSeguidos >= fallosParaAbrir) {
            abrir();
        }
    }

    public synchronized boolean estaAbierto() {
        return estado != Estado.CERRADO;
    }

    /** Qué decirle al administrador cuando el análisis no sale. */
    public synchronized String motivo() {
        if (!estaAbierto()) {
            return "";
        }
        return "El cortafuegos del análisis está abierto tras " + fallosParaAbrir
                + " fallos seguidos del proveedor. Se vuelve a intentar en "
                + descanso.toMinutes() + " minutos.";
    }

    private void abrir() {
        estado = Estado.ABIERTO;
        // El descanso se cuenta desde ahora y no desde la primera apertura: si
        // el proveedor sigue caído, cada confirmación compra otro descanso.
        reabreEn = reloj.get().plus(descanso);
    }
}
