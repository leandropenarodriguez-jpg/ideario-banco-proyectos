package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Confianza;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Hallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Combina lo que dijo cada bloque en una valoración por dimensión.
 *
 * <p>Es la parte de síntesis del método jerárquico: analizar bloque a bloque y
 * después juntar. La literatura respalda que iguala o supera al procesamiento de
 * contexto completo a un coste sustancialmente menor.
 *
 * <p>La regla de la confianza es deliberadamente conservadora: si un bloque dijo
 * «baja», la dimensión queda en baja. Promediar dejaría que dos observaciones
 * seguras taparan una insegura, y el ingeniero leería como firme algo que no lo
 * es.
 */
@Component
public class SintetizadorDeDimensiones {

    /**
     * @param porBloque lo que devolvió cada bloque, en orden
     */
    public List<ValoracionDeDimension> sintetizar(List<List<ValoracionDeDimension>> porBloque) {
        Map<DimensionDeRubrica, List<ValoracionDeDimension>> agrupadas =
                new java.util.EnumMap<>(DimensionDeRubrica.class);

        for (List<ValoracionDeDimension> bloque : porBloque) {
            for (ValoracionDeDimension valoracion : bloque) {
                agrupadas.computeIfAbsent(valoracion.dimension(), clave -> new ArrayList<>())
                        .add(valoracion);
            }
        }

        List<ValoracionDeDimension> sintetizadas = new ArrayList<>();
        for (DimensionDeRubrica dimension : DimensionDeRubrica.values()) {
            sintetizadas.add(combinar(dimension, agrupadas.getOrDefault(dimension, List.of())));
        }
        return sintetizadas;
    }

    private static ValoracionDeDimension combinar(
            DimensionDeRubrica dimension, List<ValoracionDeDimension> parciales) {

        List<ValoracionDeDimension> valoradas = parciales.stream()
                .filter(parcial -> parcial.estado() == Estado.VALORADA)
                .toList();

        // Ningún bloque supo decir nada de esta dimensión: eso es ausente, y
        // decirlo así es la única salida honesta. Inventar una valoración a
        // partir de nada es exactamente lo que la regla prohíbe.
        if (valoradas.isEmpty()) {
            return new ValoracionDeDimension(
                    dimension, Estado.AUSENTE, "", List.of(), List.of(), Confianza.BAJA);
        }

        List<Hallazgo> hallazgos = new ArrayList<>();
        valoradas.forEach(parcial -> hallazgos.addAll(parcial.hallazgos()));

        // Se conservan sin repetir y en orden de aparición: el mismo defecto
        // visto en tres bloques es una recomendación, no tres.
        LinkedHashSet<String> recomendaciones = new LinkedHashSet<>();
        valoradas.forEach(parcial -> recomendaciones.addAll(parcial.recomendaciones()));

        return new ValoracionDeDimension(
                dimension,
                Estado.VALORADA,
                unirValoraciones(valoradas),
                List.copyOf(hallazgos),
                List.copyOf(recomendaciones),
                laMenorConfianza(valoradas));
    }

    /** Las valoraciones parciales se encadenan sin reescribirse. */
    private static String unirValoraciones(List<ValoracionDeDimension> valoradas) {
        LinkedHashSet<String> textos = new LinkedHashSet<>();
        for (ValoracionDeDimension parcial : valoradas) {
            if (parcial.valoracion() != null && !parcial.valoracion().isBlank()) {
                textos.add(parcial.valoracion().strip());
            }
        }
        return String.join(" ", textos);
    }

    private static Confianza laMenorConfianza(List<ValoracionDeDimension> valoradas) {
        Confianza menor = Confianza.ALTA;
        for (ValoracionDeDimension parcial : valoradas) {
            if (parcial.confianza().ordinal() > menor.ordinal()) {
                menor = parcial.confianza();
            }
        }
        return menor;
    }
}
