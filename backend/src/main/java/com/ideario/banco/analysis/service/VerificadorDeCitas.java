package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Hallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.OrigenDelHallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Descarta lo que el análisis no puede respaldar.
 *
 * <p>Es la pieza que hace cumplible la regla de que el análisis no inventa.
 * Validar el esquema no basta: los bancos de prueba del estado del arte
 * muestran que los modelos emiten JSON válido en más del 84% de los casos pero
 * no superan el 80% de exactitud de valores, y esa diferencia es contenido
 * inventado con forma correcta. La única defensa comprobable es exigir que cada
 * observación cite algo que exista en el insumo y tirar lo que no.
 *
 * <p>Una dimensión que se queda sin hallazgos pasa a <em>ausente</em>: sostener
 * una valoración cuyos apoyos resultaron inventados sería heredar la invención.
 */
@Component
public class VerificadorDeCitas {

    private static final Logger LOGGER = LoggerFactory.getLogger(VerificadorDeCitas.class);

    /**
     * @param camposDeLaFicha campos que la ficha aporta de verdad
     * @param totalDeBloques  cuántos bloques de texto se le pasaron al modelo
     */
    public ResultadoDelAnalisis verificar(
            ResultadoDelAnalisis resultado, Set<String> camposDeLaFicha, int totalDeBloques) {

        int descartados = 0;
        List<ValoracionDeDimension> verificadas = new java.util.ArrayList<>();

        for (ValoracionDeDimension dimension : resultado.dimensiones()) {
            List<Hallazgo> sostenidos = dimension.hallazgos().stream()
                    .filter(hallazgo -> esRastreable(hallazgo, camposDeLaFicha, totalDeBloques))
                    .toList();
            descartados += dimension.hallazgos().size() - sostenidos.size();
            verificadas.add(sinApoyoEsAusente(dimension, sostenidos));
        }

        if (descartados > 0) {
            // Se cuenta, no se transcribe: el texto es dato del usuario y no va
            // al log (AGENTS.md §4). El número basta para detectar un modelo
            // que empieza a inventar más de la cuenta.
            LOGGER.warn("Análisis con {} hallazgos descartados por no ser rastreables al insumo",
                    descartados);
        }
        return new ResultadoDelAnalisis(
                resultado.versionDelPrompt(), resultado.modelo(), List.copyOf(verificadas));
    }

    /** La rúbrica se emite entera o no se guarda. */
    public void exigirRubricaCompleta(ResultadoDelAnalisis resultado) {
        Set<DimensionDeRubrica> presentes = resultado.dimensiones().stream()
                .map(ValoracionDeDimension::dimension)
                .collect(java.util.stream.Collectors.toSet());

        if (presentes.size() != DimensionDeRubrica.values().length) {
            throw new SalidaDelMotorInvalidaException(
                    "El análisis debe cubrir las seis dimensiones de la rúbrica; llegaron "
                            + presentes.size());
        }
    }

    private static boolean esRastreable(
            Hallazgo hallazgo, Set<String> camposDeLaFicha, int totalDeBloques) {

        OrigenDelHallazgo origen = hallazgo.origen();
        if (origen == null || origen.referencia() == null || origen.referencia().isBlank()) {
            return false;
        }
        return switch (origen.tipo()) {
            case CAMPO_DE_FICHA -> camposDeLaFicha.contains(origen.referencia());
            case BLOQUE_DE_TEXTO -> esIndiceDeBloqueValido(origen.referencia(), totalDeBloques);
        };
    }

    private static boolean esIndiceDeBloqueValido(String referencia, int totalDeBloques) {
        try {
            int indice = Integer.parseInt(referencia.strip());
            return indice >= 0 && indice < totalDeBloques;
        } catch (NumberFormatException noEsUnIndice) {
            return false;
        }
    }

    private static ValoracionDeDimension sinApoyoEsAusente(
            ValoracionDeDimension dimension, List<Hallazgo> sostenidos) {

        boolean sigueEnPie = dimension.estado() == Estado.VALORADA && !sostenidos.isEmpty();
        if (sigueEnPie) {
            return new ValoracionDeDimension(
                    dimension.dimension(), Estado.VALORADA, dimension.valoracion(),
                    sostenidos, dimension.recomendaciones(), dimension.confianza());
        }
        return new ValoracionDeDimension(
                dimension.dimension(), Estado.AUSENTE, "",
                List.of(), List.of(), dimension.confianza());
    }
}
