package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * La extracción corre fuera del hilo de la petición y con tiempo máximo.
 *
 * <p>Sin esto, un documento construido para tardar bloquea un hilo del servidor
 * indefinidamente: bastan unos pocos para dejar la aplicación sin capacidad de
 * atender a nadie.
 */
class ExtraccionAisladaTest {

    private ExtraccionAislada aislada;

    @AfterEach
    void cerrar() {
        if (aislada != null) {
            aislada.cerrar();
        }
    }

    @Test
    void devuelveElResultadoCuandoLaExtraccionTerminaATiempo() {
        aislada = new ExtraccionAislada(Duration.ofSeconds(5));

        TextoExtraido resultado = aislada.ejecutar(
                "informe.pdf", () -> TextoExtraido.de("contenido del informe"));

        assertThat(resultado.analizable()).isTrue();
        assertThat(resultado.texto()).isEqualTo("contenido del informe");
    }

    @Test
    void unaExtraccionQueSePasaDeTiempoSeCortaYSeMarcaNoAnalizable() {
        aislada = new ExtraccionAislada(Duration.ofMillis(200));

        TextoExtraido resultado = aislada.ejecutar("lento.pdf", () -> {
            Thread.sleep(10_000);
            return TextoExtraido.de("nunca llega");
        });

        assertThat(resultado.analizable()).isFalse();
        assertThat(resultado.motivoDeDescarte()).contains("tiempo");
    }

    @Test
    void elHiloDeLaExtraccionSeInterrumpeAlAgotarseElTiempo() throws Exception {
        // No basta con dejar de esperar: si el hilo sigue trabajando, un puñado
        // de documentos hostiles agota el ejecutor igual.
        aislada = new ExtraccionAislada(Duration.ofMillis(200));
        AtomicBoolean interrumpido = new AtomicBoolean(false);

        aislada.ejecutar("lento.pdf", () -> {
            try {
                Thread.sleep(10_000);
            } catch (InterruptedException cortado) {
                interrumpido.set(true);
                throw cortado;
            }
            return TextoExtraido.de("nunca llega");
        });

        Thread.sleep(300);
        assertThat(interrumpido).isTrue();
    }

    @Test
    void unFalloDeLaExtraccionNoSePropagaComoExcepcion() {
        // Un documento hostil no puede tumbar el análisis entero: se convierte
        // en un descarte con motivo, como el resto de los casos.
        aislada = new ExtraccionAislada(Duration.ofSeconds(5));

        TextoExtraido resultado = aislada.ejecutar("roto.pdf", () -> {
            throw new IllegalStateException("algo interno reventó");
        });

        assertThat(resultado.analizable()).isFalse();
        assertThat(resultado.motivoDeDescarte()).contains("no se pudo procesar");
    }

    @Test
    void elMotivoNuncaFiltraElDetalleInternoDelFallo() {
        aislada = new ExtraccionAislada(Duration.ofSeconds(5));

        TextoExtraido resultado = aislada.ejecutar("roto.pdf", () -> {
            throw new IllegalStateException("ruta interna /var/secreto/config");
        });

        assertThat(resultado.motivoDeDescarte()).doesNotContain("/var/secreto");
    }
}
