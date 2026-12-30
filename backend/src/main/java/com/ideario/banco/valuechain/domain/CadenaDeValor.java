package com.ideario.banco.valuechain.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * La cadena de valor de un proyecto, entera.
 *
 * <p>Es un agregado inmutable y <strong>se escribe y se lee completa</strong>.
 * Por eso no hay entidades JPA detrás: nunca se actualiza un producto suelto,
 * así que el seguimiento de cambios de un ORM no compraría nada y sí obligaría a
 * mantener seis entidades con sus relaciones perezosas. La persistencia es SQL
 * explícito, como ya se hace en las lecturas territoriales.
 *
 * <p><strong>Las relaciones van por índice, no por identificador.</strong> Cuando
 * el autor guarda por primera vez, los elementos todavía no existen en la base y
 * no tienen identificador que citar; y en un reemplazo completo los antiguos
 * dejan de existir. Referirse a la posición dentro de la propia lista hace el
 * mensaje autosuficiente: se puede validar entero antes de tocar la base.
 *
 * <p>Las invariantes están en los constructores. Un producto sin objetivo padre
 * <strong>no se puede construir</strong>, no es que se rechace al guardar: lo
 * segundo deja que exista en memoria un objeto que no significa nada, y ese
 * objeto acaba pasando por sitios donde nadie lo vuelve a mirar.
 */
public record CadenaDeValor(
        List<Causa> causas,
        List<Efecto> efectos,
        List<ObjetivoEspecifico> objetivos,
        List<Producto> productos,
        List<Actividad> actividades,
        List<Indicador> indicadores) {

    public CadenaDeValor {
        causas = List.copyOf(causas == null ? List.of() : causas);
        efectos = List.copyOf(efectos == null ? List.of() : efectos);
        objetivos = List.copyOf(objetivos == null ? List.of() : objetivos);
        productos = List.copyOf(productos == null ? List.of() : productos);
        actividades = List.copyOf(actividades == null ? List.of() : actividades);
        indicadores = List.copyOf(indicadores == null ? List.of() : indicadores);

        exigirReferenciasCoherentes(
                causas, efectos, objetivos, productos, actividades, indicadores);
    }

    public static CadenaDeValor vacia() {
        return new CadenaDeValor(
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    /** Si el autor no ha declarado absolutamente nada. */
    public boolean estaVacia() {
        return causas.isEmpty() && efectos.isEmpty() && objetivos.isEmpty()
                && productos.isEmpty() && actividades.isEmpty() && indicadores.isEmpty();
    }

    /**
     * Comprueba que cada referencia apunte a algo que existe y del tipo que
     * toca.
     *
     * <p>Se hace aquí y de una vez, antes de tocar la base: un mensaje con
     * referencias rotas se rechaza entero, y no a mitad de escribirlo.
     */
    private static void exigirReferenciasCoherentes(
            List<Causa> causas, List<Efecto> efectos, List<ObjetivoEspecifico> objetivos,
            List<Producto> productos, List<Actividad> actividades,
            List<Indicador> indicadores) {

        for (int i = 0; i < causas.size(); i++) {
            Integer padre = causas.get(i).indiceDelPadre();
            if (padre == null) {
                continue;
            }
            exigirIndice(padre, causas.size(), "La causa " + (i + 1) + " cuelga de");
            if (padre == i) {
                throw new IllegalArgumentException(
                        "La causa " + (i + 1) + " no puede colgar de sí misma");
            }
            // Solo dos niveles: una indirecta cuelga de una DIRECTA. Es la
            // invariante que la base no puede sostener sola, y por eso se
            // sostiene aquí.
            if (causas.get(padre).indiceDelPadre() != null) {
                throw new IllegalArgumentException(
                        "La causa " + (i + 1) + " cuelga de otra causa indirecta; la MGA "
                                + "solo admite causas directas y sus indirectas");
            }
        }

        for (int i = 0; i < efectos.size(); i++) {
            Integer padre = efectos.get(i).indiceDelPadre();
            if (padre == null) {
                continue;
            }
            exigirIndice(padre, efectos.size(), "El efecto " + (i + 1) + " cuelga de");
            if (padre == i) {
                throw new IllegalArgumentException(
                        "El efecto " + (i + 1) + " no puede colgar de sí mismo");
            }
            if (efectos.get(padre).indiceDelPadre() != null) {
                throw new IllegalArgumentException(
                        "El efecto " + (i + 1) + " cuelga de otro efecto indirecto");
            }
        }

        for (int i = 0; i < objetivos.size(); i++) {
            Integer causa = objetivos.get(i).indiceDeLaCausa();
            if (causa == null) {
                continue;
            }
            exigirIndice(causa, causas.size(), "El objetivo " + (i + 1) + " ataca");
            if (causas.get(causa).indiceDelPadre() != null) {
                throw new IllegalArgumentException(
                        "El objetivo " + (i + 1) + " ataca una causa indirecta; en la MGA "
                                + "los objetivos específicos salen de las causas DIRECTAS");
            }
        }

        for (int i = 0; i < productos.size(); i++) {
            exigirIndice(productos.get(i).indiceDelObjetivo(), objetivos.size(),
                    "El producto " + (i + 1) + " cuelga de");
        }

        for (int i = 0; i < actividades.size(); i++) {
            exigirIndice(actividades.get(i).indiceDelProducto(), productos.size(),
                    "La actividad " + (i + 1) + " cuelga de");
        }

        for (int i = 0; i < indicadores.size(); i++) {
            Indicador indicador = indicadores.get(i);
            String quien = "El indicador " + (i + 1);

            if (indicador.tipo().cuelgaDeProducto()) {
                exigirIndice(indicador.indiceDelPadre(), productos.size(), quien + " mide");
            } else {
                exigirIndice(indicador.indiceDelPadre(), actividades.size(), quien + " mide");
            }
        }
    }

    private static void exigirIndice(Integer indice, int total, String contexto) {
        if (indice == null || indice < 0 || indice >= total) {
            throw new IllegalArgumentException(
                    contexto + " un elemento que no existe en el envío");
        }
    }

    /**
     * Una causa del problema.
     *
     * @param indiceDelPadre nulo si es una causa <strong>directa</strong>; el
     *                       índice de la directa de la que cuelga si es indirecta
     */
    public record Causa(String descripcion, Integer indiceDelPadre) {
        public Causa {
            descripcion = Texto.exigido(descripcion, 1000, "La descripción de la causa");
        }

        public boolean esDirecta() {
            return indiceDelPadre == null;
        }

        public short profundidad() {
            return (short) (esDirecta() ? 1 : 2);
        }
    }

    /** Un efecto del problema. Misma forma que la causa, y por la misma razón. */
    public record Efecto(String descripcion, Integer indiceDelPadre) {
        public Efecto {
            descripcion = Texto.exigido(descripcion, 1000, "La descripción del efecto");
        }

        public boolean esDirecto() {
            return indiceDelPadre == null;
        }

        public short profundidad() {
            return (short) (esDirecto() ? 1 : 2);
        }
    }

    /**
     * @param indiceDeLaCausa la causa DIRECTA que este objetivo ataca. Opcional:
     *                        los objetivos que ya existían se migraron sin ella
     *                        porque nadie declaró nunca esa relación, y el autor
     *                        puede rellenar la cadena por partes. Que falte es un
     *                        hallazgo de la revisión, no un error de formato.
     */
    public record ObjetivoEspecifico(String descripcion, Integer indiceDeLaCausa) {
        public ObjetivoEspecifico {
            descripcion = Texto.exigido(descripcion, 1000, "La descripción del objetivo");
        }
    }

    /** Un producto. Cuelga de un objetivo específico, y eso no es opcional. */
    public record Producto(String nombre, String descripcion, Integer indiceDelObjetivo) {
        public Producto {
            nombre = Texto.exigido(nombre, 300, "El nombre del producto");
            descripcion = Texto.opcional(descripcion, 2000, "La descripción del producto");
            if (indiceDelObjetivo == null) {
                throw new IllegalArgumentException(
                        "Un producto que no responde a ningún objetivo específico no "
                                + "pertenece a la cadena de valor de este proyecto");
            }
        }
    }

    /** Una actividad. Cuelga de un producto, y tampoco es opcional. */
    public record Actividad(String nombre, String descripcion, Integer indiceDelProducto) {
        public Actividad {
            nombre = Texto.exigido(nombre, 300, "El nombre de la actividad");
            descripcion = Texto.opcional(descripcion, 2000, "La descripción de la actividad");
            if (indiceDelProducto == null) {
                throw new IllegalArgumentException(
                        "Una actividad que no produce nada no pertenece a la cadena");
            }
        }
    }

    /**
     * Un indicador.
     *
     * <p>Casi todo es opcional porque el autor guarda borradores a medias y
     * exigirlo aquí le impediría guardar. Que falten la unidad o la meta es
     * exactamente uno de los hallazgos que la revisión automática va a reportar
     * —ahí sí importa—, pero eso es comprobar, no impedir escribir.
     */
    public record Indicador(
            TipoDeIndicador tipo,
            Integer indiceDelPadre,
            String nombre,
            String unidad,
            BigDecimal lineaBase,
            BigDecimal meta,
            String formula,
            String fuenteDeVerificacion,
            boolean acumulativo,
            boolean principal) {

        public Indicador {
            if (tipo == null) {
                throw new IllegalArgumentException(
                        "Un indicador sin tipo no se sabe qué mide ni de qué cuelga");
            }
            if (indiceDelPadre == null) {
                throw new IllegalArgumentException("Un indicador sin padre no mide nada");
            }
            nombre = Texto.exigido(nombre, 300, "El nombre del indicador");
            unidad = Texto.opcional(unidad, 60, "La unidad del indicador");
            formula = Texto.opcional(formula, 500, "La fórmula del indicador");
            fuenteDeVerificacion = Texto.opcional(
                    fuenteDeVerificacion, 500, "La fuente de verificación");
        }
    }

    /** Recorte y comprobación de longitudes, en un solo sitio. */
    private static final class Texto {

        private Texto() {
        }

        static String exigido(String valor, int maximo, String que) {
            String limpio = valor == null ? "" : valor.strip();
            if (limpio.isEmpty()) {
                throw new IllegalArgumentException(que + " no puede quedar vacía");
            }
            return acotar(limpio, maximo, que);
        }

        static String opcional(String valor, int maximo, String que) {
            String limpio = valor == null ? null : valor.strip();
            if (limpio == null || limpio.isEmpty()) {
                return null;
            }
            return acotar(limpio, maximo, que);
        }

        /**
         * Se rechaza en vez de recortar. Recortar guardaría un texto distinto
         * del que el autor escribió sin decírselo, y lo descubriría al releer
         * su proyecto meses después.
         */
        private static String acotar(String valor, int maximo, String que) {
            if (valor.length() > maximo) {
                throw new IllegalArgumentException(
                        que + " se pasa de " + maximo + " caracteres");
            }
            return valor;
        }
    }
}
