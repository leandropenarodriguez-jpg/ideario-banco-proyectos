package com.ideario.banco.shared.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Ventana fija de intentos por clave (AGENTS.md §4).
 *
 * <p>Vive en memoria y por instancia con tope estricto de entradas y purga
 * amortizada para evitar agotamiento de memoria o barridos O(N) en cada
 * petición ante rotación masiva de direcciones IP.
 */
public class ControlDeTasa {

    private static final int MAXIMO_CLAVES = 10_000;
    private static final Duration INTERVALO_DE_PURGA = Duration.ofSeconds(30);

    private final int maximoIntentos;
    private final Duration ventana;
    private final int maximoClaves;
    private final Map<String, Ventana> ventanasPorClave = new ConcurrentHashMap<>();
    private final AtomicReference<Instant> proximaPurga = new AtomicReference<>(Instant.EPOCH);

    public ControlDeTasa(int maximoIntentos, Duration ventana) {
        this(maximoIntentos, ventana, MAXIMO_CLAVES);
    }

    public ControlDeTasa(int maximoIntentos, Duration ventana, int maximoClaves) {
        this.maximoIntentos = maximoIntentos;
        this.ventana = ventana;
        this.maximoClaves = maximoClaves;
    }

    /** @return {@code true} si el intento cabe dentro del límite */
    public boolean permite(String clave, Instant ahora) {
        purgarSiCorresponde(ahora);

        Ventana existente = ventanasPorClave.get(clave);
        if (existente == null && ventanasPorClave.size() >= maximoClaves) {
            purgarVencidas(ahora);
            if (ventanasPorClave.size() >= maximoClaves) {
                // Mapa saturado bajo inundación de IPs: denegar en lugar de crecer sin límite.
                return false;
            }
        }

        Ventana actual = ventanasPorClave.compute(clave, (ignorada, anterior) ->
                anterior == null || anterior.haVencido(ahora) ? new Ventana(ahora) : anterior);
        return actual.registrarIntento() <= maximoIntentos;
    }

    public int segundosParaReintentar(String clave, Instant ahora) {
        Ventana actual = ventanasPorClave.get(clave);
        if (actual == null || actual.haVencido(ahora)) {
            if (ventanasPorClave.size() >= maximoClaves) {
                return (int) Math.max(1, ventana.toSeconds());
            }
            return 0;
        }
        long restantes = Duration.between(ahora, actual.inicio.plus(ventana)).toSeconds();
        return (int) Math.max(1, restantes);
    }

    private void purgarSiCorresponde(Instant ahora) {
        Instant programada = proximaPurga.get();
        if (!ahora.isBefore(programada)
                && proximaPurga.compareAndSet(programada, ahora.plus(INTERVALO_DE_PURGA))) {
            purgarVencidas(ahora);
        }
    }

    private void purgarVencidas(Instant ahora) {
        ventanasPorClave.values().removeIf(ventanaExistente -> ventanaExistente.haVencido(ahora));
    }

    private final class Ventana {

        private final Instant inicio;
        private final AtomicInteger intentos = new AtomicInteger();

        private Ventana(Instant inicio) {
            this.inicio = inicio;
        }

        private boolean haVencido(Instant ahora) {
            return !ahora.isBefore(inicio.plus(ventana));
        }

        private int registrarIntento() {
            return intentos.incrementAndGet();
        }
    }
}
