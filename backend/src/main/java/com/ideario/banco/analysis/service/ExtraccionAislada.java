package com.ideario.banco.analysis.service;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ejecuta una extracción fuera del hilo de la petición y con tiempo máximo.
 *
 * <p>Un documento se puede construir para que su lectura tarde muchísimo. Sin
 * este aislamiento, unos pocos bastan para dejar al servidor sin hilos con los
 * que atender a nadie.
 *
 * <p>Al agotarse el tiempo <strong>se interrumpe</strong> la tarea, no solo se
 * deja de esperar: si el hilo siguiera trabajando, el ejecutor se llenaría
 * igual y el tope no serviría de nada.
 */
public class ExtraccionAislada implements AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExtraccionAislada.class);

    private final ExecutorService ejecutor;
    private final Duration tiempoMaximo;

    public ExtraccionAislada(Duration tiempoMaximo) {
        this.tiempoMaximo = tiempoMaximo;
        // Un hilo por tarea y virtual: la extracción es sobre todo espera de
        // entrada/salida, y un grupo fijo se llenaría con los documentos lentos.
        this.ejecutor = Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * @param nombre solo para la traza; nunca se usa como ruta ni se registra el
     *               contenido del documento
     */
    public TextoExtraido ejecutar(String nombre, Callable<TextoExtraido> extraccion) {
        Future<TextoExtraido> tarea = ejecutor.submit(extraccion);
        try {
            return tarea.get(tiempoMaximo.toMillis(), TimeUnit.MILLISECONDS);

        } catch (TimeoutException agotado) {
            tarea.cancel(true);
            LOGGER.warn("Extracción cortada por tiempo en un documento");
            return TextoExtraido.noAnalizable(
                    "El documento tardó más del tiempo admitido y no se analizó");

        } catch (ExecutionException fallo) {
            // Se registra el tipo, nunca el mensaje: puede llevar rutas internas
            // o fragmentos del documento, que es dato del usuario.
            LOGGER.warn("Extracción fallida: {}", fallo.getCause() == null
                    ? fallo.getClass().getSimpleName()
                    : fallo.getCause().getClass().getSimpleName());
            return TextoExtraido.noAnalizable("El documento no se pudo procesar");

        } catch (InterruptedException cortado) {
            Thread.currentThread().interrupt();
            tarea.cancel(true);
            return TextoExtraido.noAnalizable("El documento no se pudo procesar");
        }
    }

    @Override
    public void close() {
        cerrar();
    }

    public void cerrar() {
        ejecutor.shutdownNow();
    }
}
