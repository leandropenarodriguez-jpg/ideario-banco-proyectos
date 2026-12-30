package com.ideario.banco.taxonomy.api;

import java.util.List;

/**
 * Diff de una carga contra el estado actual, por nivel. Es lo que devuelve la
 * simulación —para que el administrador vea qué quedaría desactivado antes de
 * aplicar a ciegas— y también el resultado real de la aplicación.
 */
public record ResultadoDeCarga(
        String version,
        NivelDeCarga universidades,
        NivelDeCarga facultades,
        NivelDeCarga asignaturas,
        NivelDeCarga grupos) {

    public record NivelDeCarga(
            int creaciones,
            int actualizaciones,
            int desactivaciones,
            int sinCambios,
            List<String> creadas,
            List<String> actualizadas,
            List<String> desactivadas) {

        public static NivelDeCarga de(
                List<String> creadas,
                List<String> actualizadas,
                List<String> desactivadas,
                int sinCambios) {
            return new NivelDeCarga(
                    creadas.size(), actualizadas.size(), desactivadas.size(), sinCambios,
                    List.copyOf(creadas), List.copyOf(actualizadas), List.copyOf(desactivadas));
        }
    }
}
