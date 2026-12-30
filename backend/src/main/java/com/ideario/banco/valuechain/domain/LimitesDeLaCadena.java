package com.ideario.banco.valuechain.domain;

/**
 * Topes de tamaño de la cadena.
 *
 * <p>No son prudencia genérica: el endpoint recibe la cadena entera en un
 * cuerpo, así que <strong>cada tope existe por un ataque concreto</strong>. Un
 * envío con cien mil actividades no es un proyecto, es una forma barata de
 * agotar la memoria del servidor y de dejar la tabla llena de basura que después
 * hay que borrar a mano.
 *
 * <p>Los números salen de los tres proyectos MGA reales analizados el 12-ago
 * (ver {@code ANALISIS_PROYECTOS_REALES_MGA.md}), multiplicados con holgura: el
 * mayor de ellos, Queso Costeño, opera en 27 municipios con 36 meses de
 * ejecución y no se acerca ni de lejos a estos límites. Un tope que estorbe a un
 * proyecto legítimo estaría mal puesto.
 */
public record LimitesDeLaCadena(
        int maxCausas,
        int maxEfectos,
        int maxObjetivos,
        int maxProductos,
        int maxActividades,
        int maxIndicadores) {

    public static LimitesDeLaCadena porDefecto() {
        return new LimitesDeLaCadena(60, 60, 40, 150, 600, 400);
    }

    /**
     * @throws IllegalArgumentException con el tope que se pasó y por cuánto. Un
     *                                  «demasiado grande» a secas obliga al autor
     *                                  a adivinar qué recortar.
     */
    public void exigirQueQuepa(CadenaDeValor cadena) {
        exigir(cadena.causas().size(), maxCausas, "causas");
        exigir(cadena.efectos().size(), maxEfectos, "efectos");
        exigir(cadena.objetivos().size(), maxObjetivos, "objetivos específicos");
        exigir(cadena.productos().size(), maxProductos, "productos");
        exigir(cadena.actividades().size(), maxActividades, "actividades");
        exigir(cadena.indicadores().size(), maxIndicadores, "indicadores");
    }

    private static void exigir(int cuantos, int tope, String que) {
        if (cuantos > tope) {
            throw new IllegalArgumentException(
                    "La cadena de valor trae " + cuantos + " " + que
                            + " y el máximo son " + tope);
        }
    }
}
