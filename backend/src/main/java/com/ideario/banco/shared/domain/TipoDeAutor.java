package com.ideario.banco.shared.domain;

/**
 * Traduce el rol de la cuenta al tipo de autor que viaja en las respuestas.
 *
 * <p>Vive aquí, y no en cada módulo que lo necesita, porque es un valor del
 * contrato: el frontend solo sabe interpretar {@code estudiante} y
 * {@code profesor}. Dos módulos decidiéndolo por separado acabarían discrepando
 * el día que aparezca un rol nuevo, y la pantalla no tendría forma de saber cuál
 * de los dos tiene razón.
 */
public final class TipoDeAutor {

    private TipoDeAutor() {
    }

    /**
     * El administrador no firma proyectos, así que cualquier rol distinto de
     * profesor se presenta como estudiante antes que emitir un valor que la
     * pantalla no sabe leer.
     */
    public static String desdeRol(String rol) {
        return "PROFESOR".equals(rol) ? "profesor" : "estudiante";
    }
}
