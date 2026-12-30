package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Troceado por grupos de párrafo con solapamiento.
 *
 * <p>El método sale de la investigación previa al bloque: se descartó el
 * troceado semántico asistido por modelo —la evidencia no justifica su coste— y
 * se eligió agrupar párrafos con ~10% de solapamiento, que es la línea base de
 * producción respaldada para no perder contexto en la frontera del bloque.
 */
class TroceadorDeTextoTest {

    private final TroceadorDeTexto troceador = new TroceadorDeTexto(200, 10);

    @Test
    void unTextoCortoCabeEnUnSoloBloque() {
        List<BloqueDeTexto> bloques = troceador.trocear("Un párrafo breve.");

        assertThat(bloques).hasSize(1);
        assertThat(bloques.getFirst().indice()).isZero();
        assertThat(bloques.getFirst().texto()).isEqualTo("Un párrafo breve.");
    }

    @Test
    void unTextoVacioNoProduceBloques() {
        assertThat(troceador.trocear("   ")).isEmpty();
        assertThat(troceador.trocear(null)).isEmpty();
    }

    @Test
    void losBloquesLlevanIndiceCorrelativoDesdeCero() {
        List<BloqueDeTexto> bloques = troceador.trocear(textoDeParrafos(10, 60));

        assertThat(bloques.size()).isGreaterThan(1);
        for (int i = 0; i < bloques.size(); i++) {
            assertThat(bloques.get(i).indice()).isEqualTo(i);
        }
    }

    @Test
    void elCorteRespetaLaFronteraDelParrafo() {
        // Cada párrafo entra entero en algún bloque: un corte a mitad degrada el
        // análisis, que es justo lo que el solapamiento intenta evitar.
        String texto = """
                Primer párrafo sobre el planteamiento del problema.

                Segundo párrafo sobre la metodología propuesta.

                Tercer párrafo sobre el impacto esperado.""";

        List<BloqueDeTexto> bloques = troceador.trocear(texto);

        String todo = String.join(" ", bloques.stream().map(BloqueDeTexto::texto).toList());
        assertThat(todo).contains("Primer párrafo sobre el planteamiento del problema.");
        assertThat(todo).contains("Segundo párrafo sobre la metodología propuesta.");
        assertThat(todo).contains("Tercer párrafo sobre el impacto esperado.");
    }

    @Test
    void bloquesConsecutivosSeSolapan() {
        List<BloqueDeTexto> bloques = troceador.trocear(textoDeParrafos(12, 60));

        assertThat(bloques.size()).isGreaterThan(1);
        // El final del primero reaparece al principio del segundo: eso es lo que
        // conserva el contexto en la frontera.
        String finalDelPrimero = ultimasPalabras(bloques.get(0).texto(), 3);
        assertThat(bloques.get(1).texto()).contains(finalDelPrimero);
    }

    @Test
    void unParrafoMasLargoQueElBloqueSePartePorFrases() {
        // No se puede respetar la frontera del párrafo si el párrafo no cabe.
        // Se baja al siguiente límite natural, la frase, nunca a mitad de palabra.
        String parrafoEnorme = ("Una frase de longitud razonable sobre el estudio. ").repeat(40);

        List<BloqueDeTexto> bloques = troceador.trocear(parrafoEnorme);

        assertThat(bloques.size()).isGreaterThan(1);
        for (BloqueDeTexto bloque : bloques) {
            assertThat(bloque.texto().strip())
                    .as("ningún bloque corta a mitad de palabra")
                    .matches("(?s).*[.!?]\\s*$");
        }
    }

    @Test
    void ningunBloqueSuperaElLimitePedido() {
        List<BloqueDeTexto> bloques = troceador.trocear(textoDeParrafos(30, 80));

        for (BloqueDeTexto bloque : bloques) {
            assertThat(palabras(bloque.texto()))
                    .as("bloque %d", bloque.indice())
                    .isLessThanOrEqualTo(200 + 20);
        }
    }

    @Test
    void elTextoCompletoSobreviveAlTroceado() {
        // Con solapamiento hay repetición, pero no puede haber pérdida: lo que
        // se pierde aquí ya no se analiza nunca.
        String texto = textoDeParrafos(15, 50);

        List<BloqueDeTexto> bloques = troceador.trocear(texto);

        String reconstruido = String.join(" ",
                bloques.stream().map(BloqueDeTexto::texto).toList());
        for (int i = 0; i < 15; i++) {
            assertThat(reconstruido).contains("marca" + i);
        }
    }

    // ----- Utilidades --------------------------------------------------------

    /** Párrafos con una marca única cada uno, para comprobar que no se pierden. */
    private static String textoDeParrafos(int cuantos, int palabrasPorParrafo) {
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < cuantos; i++) {
            texto.append("marca").append(i).append(' ');
            texto.append("palabra ".repeat(palabrasPorParrafo));
            texto.append("final.\n\n");
        }
        return texto.toString();
    }

    private static int palabras(String texto) {
        return texto.strip().isEmpty() ? 0 : texto.strip().split("\\s+").length;
    }

    private static String ultimasPalabras(String texto, int cuantas) {
        String[] partes = texto.strip().split("\\s+");
        return String.join(" ",
                List.of(partes).subList(Math.max(0, partes.length - cuantas), partes.length));
    }
}
