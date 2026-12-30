package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.service.TextoDelProyectoService.DocumentoAnalizable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Compone lo que se analiza: la ficha declarada más el texto de los adjuntos.
 *
 * <p>Los nombres de los campos son los del contrato del frontend, no los de la
 * base de datos. Así, cuando un hallazgo cita `metodologia`, la interfaz puede
 * llevar al usuario exactamente a ese control de la ficha.
 *
 * <p>Los documentos que no se pudieron analizar viajan aparte, listados. El
 * modelo tiene que saber que existen pero que no se leyeron: sin eso, un
 * proyecto con todos sus anexos ilegibles parecería un proyecto sin anexos, y
 * la dimensión de completitud saldría mal juzgada.
 */
@Component
public class EnsambladorDelInsumo {

    private final TroceadorDeTexto troceador;

    public EnsambladorDelInsumo(TroceadorDeTexto troceador) {
        this.troceador = troceador;
    }

    public InsumoDelAnalisis ensamblar(
            Map<String, String> ficha, List<DocumentoAnalizable> documentos) {

        List<BloqueDeTexto> bloques = new ArrayList<>();
        List<String> noAnalizables = new ArrayList<>();

        for (DocumentoAnalizable documento : documentos) {
            if (!documento.texto().analizable()) {
                noAnalizables.add(documento.nombre() + " — " + documento.texto().motivoDeDescarte());
                continue;
            }
            // Los índices siguen corriendo entre documentos: dos bloques nunca
            // comparten índice, o una cita sería ambigua.
            bloques.addAll(troceador.trocear(
                    documento.texto().texto(), documento.nombre(), bloques.size()));
        }

        return new InsumoDelAnalisis(
                new LinkedHashMap<>(ficha), List.copyOf(bloques), List.copyOf(noAnalizables));
    }

    /**
     * Campos de la ficha que el análisis mira, con el nombre que usa el
     * frontend. El orden es el de lectura de la ficha, no el del esquema.
     */
    public static Map<String, String> fichaDe(
            String titulo, String resumen, String planteamientoProblema, String justificacion,
            String objetivoGeneral, List<String> objetivosEspecificos, String metodologia,
            String impacto, List<String> palabrasClave) {

        Map<String, String> ficha = new LinkedHashMap<>();
        ficha.put("titulo", titulo);
        ficha.put("resumen", resumen);
        ficha.put("planteamientoProblema", planteamientoProblema);
        ficha.put("justificacion", justificacion);
        ficha.put("objetivoGeneral", objetivoGeneral);
        ficha.put("objetivosEspecificos", unaLinaPorElemento(objetivosEspecificos));
        ficha.put("metodologia", metodologia);
        ficha.put("impacto", impacto);
        ficha.put("palabrasClave", palabrasClave == null ? null : String.join(", ", palabrasClave));
        return ficha;
    }

    private static String unaLinaPorElemento(List<String> valores) {
        return valores == null || valores.isEmpty() ? null : String.join("\n", valores);
    }
}
