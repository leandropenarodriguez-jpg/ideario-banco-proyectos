package com.ideario.banco.analysis.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Trocea el texto en bloques que respetan sus fronteras naturales.
 *
 * <p>Agrupa párrafos hasta llenar el bloque y arrastra un solapamiento al
 * siguiente. Es el método elegido tras la investigación previa: se descartó el
 * troceado semántico asistido por modelo —la evidencia publicada no justifica su
 * coste, y hay trabajo que encuentra que los trozos fijos lo igualan— y se
 * mantuvo el solapamiento del 10%, que sí es la línea base respaldada para no
 * perder contexto justo en la frontera.
 *
 * <p>La jerarquía de corte es: párrafo, y si un párrafo no cabe, frase. Nunca a
 * mitad de palabra: un corte así degrada el análisis del bloque entero.
 */
@Component
public class TroceadorDeTexto {

    private final int palabrasPorBloque;
    private final int porcentajeDeSolapamiento;

    public TroceadorDeTexto(int palabrasPorBloque, int porcentajeDeSolapamiento) {
        this.palabrasPorBloque = palabrasPorBloque;
        this.porcentajeDeSolapamiento = porcentajeDeSolapamiento;
    }

    public TroceadorDeTexto() {
        this(700, 10);
    }

    public List<BloqueDeTexto> trocear(String texto) {
        return trocear(texto, null, 0);
    }

    /**
     * @param documento     de qué adjunto sale, para que el hallazgo lo cite
     * @param indiceInicial desde qué número numerar, para encadenar documentos
     *                      sin que dos bloques compartan índice
     */
    public List<BloqueDeTexto> trocear(String texto, String documento, int indiceInicial) {
        if (texto == null || texto.isBlank()) {
            return List.of();
        }

        List<String> unidades = enUnidadesQueCaben(texto);
        List<BloqueDeTexto> bloques = new ArrayList<>();
        List<String> acumulado = new ArrayList<>();
        int palabrasAcumuladas = 0;

        for (String unidad : unidades) {
            int palabrasDeLaUnidad = contarPalabras(unidad);

            if (palabrasAcumuladas > 0 && palabrasAcumuladas + palabrasDeLaUnidad > palabrasPorBloque) {
                bloques.add(new BloqueDeTexto(
                        indiceInicial + bloques.size(), documento, String.join("\n\n", acumulado)));
                acumulado = solapamientoDe(acumulado);
                palabrasAcumuladas = acumulado.stream().mapToInt(TroceadorDeTexto::contarPalabras).sum();
            }

            acumulado.add(unidad);
            palabrasAcumuladas += palabrasDeLaUnidad;
        }

        if (!acumulado.isEmpty()) {
            bloques.add(new BloqueDeTexto(
                    indiceInicial + bloques.size(), documento, String.join("\n\n", acumulado)));
        }
        return bloques;
    }

    /**
     * Párrafos, y los que no caben partidos en frases. Un párrafo más largo que
     * el bloque no se puede respetar entero, así que se baja al siguiente
     * límite natural en vez de cortar por donde toque.
     */
    private List<String> enUnidadesQueCaben(String texto) {
        List<String> unidades = new ArrayList<>();
        for (String parrafo : texto.split("\\n\\s*\\n")) {
            String limpio = parrafo.strip();
            if (limpio.isEmpty()) {
                continue;
            }
            if (contarPalabras(limpio) <= palabrasPorBloque) {
                unidades.add(limpio);
            } else {
                unidades.addAll(enFrasesQueCaben(limpio));
            }
        }
        return unidades;
    }

    /** Agrupa frases hasta llenar el bloque, sin partir ninguna. */
    private List<String> enFrasesQueCaben(String parrafo) {
        List<String> grupos = new ArrayList<>();
        StringBuilder grupo = new StringBuilder();
        int palabras = 0;

        for (String frase : parrafo.split("(?<=[.!?])\\s+")) {
            int palabrasDeLaFrase = contarPalabras(frase);
            if (palabras > 0 && palabras + palabrasDeLaFrase > palabrasPorBloque) {
                grupos.add(grupo.toString().strip());
                grupo = new StringBuilder();
                palabras = 0;
            }
            grupo.append(frase).append(' ');
            palabras += palabrasDeLaFrase;
        }
        if (!grupo.isEmpty()) {
            grupos.add(grupo.toString().strip());
        }
        return grupos;
    }

    /**
     * Últimas unidades del bloque que se arrastran al siguiente, hasta cubrir el
     * porcentaje pedido. Se arrastran unidades enteras: arrastrar media frase
     * daría un comienzo de bloque ilegible.
     */
    private List<String> solapamientoDe(List<String> acumulado) {
        int objetivo = Math.max(1, palabrasPorBloque * porcentajeDeSolapamiento / 100);
        List<String> solapadas = new ArrayList<>();
        int palabras = 0;

        for (int i = acumulado.size() - 1; i >= 0 && palabras < objetivo; i--) {
            String unidad = acumulado.get(i);
            // Una unidad que por sí sola supera el objetivo no se arrastra
            // entera: duplicaría medio bloque en cada corte.
            if (palabras > 0 && palabras + contarPalabras(unidad) > objetivo * 2) {
                break;
            }
            solapadas.addFirst(unidad);
            palabras += contarPalabras(unidad);
        }
        return solapadas;
    }

    private static int contarPalabras(String texto) {
        String limpio = texto.strip();
        return limpio.isEmpty() ? 0 : (int) Arrays.stream(limpio.split("\\s+")).count();
    }
}
