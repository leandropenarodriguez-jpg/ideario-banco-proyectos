package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Confianza;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Convierte la rúbrica en un veredicto: aprobar o devolver.
 *
 * <p><strong>La máquina no rechaza nunca.</strong> Rechazar es terminal —solo un
 * administrador de nivel superior puede deshacerlo— y cerrarle la puerta a un
 * proyecto por lo que dijo un modelo es la decisión de más peso que este sistema
 * puede tomar. Devolver es reversible, deja al autor algo que corregir y pone a
 * una persona de vuelta en el circuito. Esa asimetría es intencionada y no una
 * simplificación pendiente de completar.
 *
 * <p>Se devuelve, y no se aprueba, en cuanto aparece cualquiera de estas tres:
 *
 * <ul>
 *   <li>una dimensión <em>ausente</em>: el proyecto no aporta con qué juzgarla,
 *       y aprobar igual sería aprobar lo que nadie ha leído;
 *   <li>una dimensión con confianza <em>baja</em>: el modelo dice que no está
 *       seguro, y convertir esa duda en una aprobación firme es justo lo que la
 *       verificación de citas existe para impedir;
 *   <li>una rúbrica incompleta: si faltan dimensiones no hay sobre qué decidir.
 * </ul>
 */
@Service
public class EvaluadorDeRubrica {

    public VeredictoDelAnalisis veredicto(ResultadoDelAnalisis resultado) {
        List<ValoracionDeDimension> dimensiones = resultado.dimensiones();

        if (dimensiones.size() < DimensionDeRubrica.values().length) {
            return new VeredictoDelAnalisis(false, "El análisis automático no cubrió la rúbrica "
                    + "completa, así que el proyecto vuelve a revisión humana.");
        }

        List<ValoracionDeDimension> flojas = dimensiones.stream()
                .filter(EvaluadorDeRubrica::noSostieneUnaAprobacion)
                .toList();

        if (flojas.isEmpty()) {
            return new VeredictoDelAnalisis(true,
                    "Aprobado por análisis automático: las seis dimensiones de la rúbrica "
                            + "quedaron valoradas con confianza suficiente.");
        }
        return new VeredictoDelAnalisis(false, motivoDeLaDevolucion(flojas));
    }

    private static boolean noSostieneUnaAprobacion(ValoracionDeDimension valoracion) {
        return valoracion.estado() == Estado.AUSENTE
                || valoracion.confianza() == Confianza.BAJA;
    }

    /**
     * Devolver sin decir qué corregir deja al autor sin nada que hacer. Es la
     * misma exigencia que se le hace a una persona en {@code ValidacionService},
     * y no se relaja porque quien decida sea una máquina.
     */
    private static String motivoDeLaDevolucion(List<ValoracionDeDimension> flojas) {
        StringBuilder motivo = new StringBuilder(
                "El análisis automático no encontró base suficiente para aprobar. "
                        + "Conviene revisar:");

        for (ValoracionDeDimension valoracion : flojas) {
            motivo.append("\n\n").append(valoracion.dimension().titulo()).append(": ")
                    .append(valoracion.estado() == Estado.AUSENTE
                            ? "el proyecto no aporta material para valorarla."
                            : "la valoración no es concluyente.");
        }

        Set<String> recomendaciones = flojas.stream()
                .flatMap(valoracion -> valoracion.recomendaciones().stream())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (!recomendaciones.isEmpty()) {
            motivo.append("\n\nRecomendaciones:");
            recomendaciones.forEach(recomendacion -> motivo.append("\n- ").append(recomendacion));
        }
        return motivo.toString();
    }
}
