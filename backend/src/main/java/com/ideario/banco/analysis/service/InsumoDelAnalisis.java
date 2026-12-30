package com.ideario.banco.analysis.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lo que se le pasa al modelo: la ficha estructurada más el texto de los
 * adjuntos.
 *
 * <p>La Planeación §7.4 lo dice y el orden importa: <strong>la ficha manda y el
 * documento complementa</strong>. La ficha es lo que el autor declaró campo por
 * campo, y es justamente por lo que se capturó estructurada desde el principio;
 * el documento aporta detalle, no sustituye lo declarado.
 *
 * <p>{@code camposPresentes} y el número de bloques son lo que el verificador de
 * citas usa para decidir si un hallazgo se puede rastrear. Un campo que la ficha
 * no trae no está aquí, así que citarlo delata invención.
 */
public record InsumoDelAnalisis(
        Map<String, String> ficha,
        List<BloqueDeTexto> bloques,
        List<String> documentosNoAnalizables) {

    /** Campos que la ficha aporta de verdad, con contenido. */
    public Set<String> camposPresentes() {
        return ficha.entrySet().stream()
                .filter(campo -> campo.getValue() != null && !campo.getValue().isBlank())
                .map(Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public int totalDeBloques() {
        return bloques.size();
    }

    /** Sin el contenido: la ficha y el texto son datos del usuario. */
    @Override
    public String toString() {
        return "InsumoDelAnalisis{campos=" + camposPresentes().size()
                + ", bloques=" + bloques.size()
                + ", noAnalizables=" + documentosNoAnalizables.size() + "}";
    }
}
