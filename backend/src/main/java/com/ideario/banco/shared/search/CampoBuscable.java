package com.ideario.banco.shared.search;

/**
 * Un campo por el que se puede buscar y cómo tiene que casar el término.
 *
 * <p>El escalón que ocupa <strong>no se declara aquí</strong>: es la posición
 * del campo en la lista que recibe {@link RelevanciaDeBusqueda}. Poner el número
 * al lado del campo obligaría a mantener a mano dos cosas que ya dicen lo mismo,
 * y un ranking con dos campos en el escalón 4 y ninguno en el 5 no falla: solo
 * ordena raro y nadie sabe por qué.
 *
 * @param columna     expresión SQL del campo, con su alias de tabla ya puesto
 *                    ({@code "municipio.name"}). Es SQL que se concatena, así
 *                    que la escriben las consultas del servidor y nunca llega
 *                    de fuera.
 * @param coincidencia cómo casa el término contra ese campo
 */
public record CampoBuscable(String columna, Coincidencia coincidencia) {

    public enum Coincidencia {

        /** El campo entero es el término. Un código de proyecto, una sigla. */
        EXACTA,

        /** El campo empieza por el término. */
        EMPIEZA,

        /** El término aparece en cualquier parte del campo. */
        CONTIENE
    }

    public CampoBuscable {
        if (columna == null || columna.isBlank()) {
            throw new IllegalArgumentException("El campo buscable necesita una columna");
        }
        if (coincidencia == null) {
            throw new IllegalArgumentException("El campo buscable necesita una coincidencia");
        }
    }

    public static CampoBuscable exacta(String columna) {
        return new CampoBuscable(columna, Coincidencia.EXACTA);
    }

    public static CampoBuscable empiezaPor(String columna) {
        return new CampoBuscable(columna, Coincidencia.EMPIEZA);
    }

    public static CampoBuscable contiene(String columna) {
        return new CampoBuscable(columna, Coincidencia.CONTIENE);
    }
}
