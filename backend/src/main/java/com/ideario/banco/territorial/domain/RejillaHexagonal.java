package com.ideario.banco.territorial.domain;

import java.util.Objects;

/**
 * Rejilla hexagonal sobre la que se agrupa el mapa de calor.
 *
 * <h2>Por qué no se usa H3</h2>
 *
 * H3, la biblioteca de Uber, es el estándar para esto y resuelve bien la
 * curvatura de la Tierra. Aquí se descartó con un dato concreto: el territorio
 * sembrado va de <strong>7,38° a 13,37° de latitud</strong>, una franja pegada
 * al ecuador. La deformación de una rejilla plana crece con el coseno de la
 * latitud, y en ese rango va de 0,992 a 0,973 — <strong>un 2 % de variación de
 * un extremo a otro</strong>. Sobre un mapa que ni siquiera dibuja la mancha
 * por debajo de veinte proyectos y que reparte en tramos fijos, corregir ese
 * 2 % no cambia un solo hexágono de tramo.
 *
 * <p>Lo que sí cambiaba era el despliegue: el enlace Java de H3 es JNI y
 * arrastra binarios nativos por sistema operativo, y la alternativa
 * {@code h3-pg} obliga a instalar una extensión en PostgreSQL. Dos piezas
 * frágiles en el arranque a cambio de una precisión que el propio mapa se niega
 * a mostrar. Esto es aritmética pura: sin código nativo, sin extensión, y
 * comprobable con pruebas normales.
 *
 * <p><strong>Si el proyecto sale de la franja tropical, esta decisión se
 * revisa.</strong> Por encima de unos 30° de latitud la deformación deja de ser
 * despreciable y H3 pasa a estar justificado.
 *
 * <h2>Cómo funciona</h2>
 *
 * Hexágonos de punta arriba en coordenadas axiales sobre una proyección
 * equirrectangular. Cada punto cae en exactamente uno: la pertenencia se decide
 * redondeando en coordenadas cúbicas, que es lo que evita los huecos y los
 * solapes que produce redondear en el plano.
 */
public final class RejillaHexagonal {

    /**
     * Latitud de referencia para la escala este-oeste: el centro del territorio
     * sembrado. Un meridiano mide lo mismo en todas partes, pero un paralelo se
     * acorta al alejarse del ecuador; sin este factor los hexágonos saldrían
     * estirados a lo ancho.
     */
    private static final double LATITUD_DE_REFERENCIA = 10.4;

    private static final double COSENO_DE_REFERENCIA =
            Math.cos(Math.toRadians(LATITUD_DE_REFERENCIA));

    private static final double RAIZ_DE_TRES = Math.sqrt(3.0);

    private RejillaHexagonal() {
    }

    /**
     * En qué hexágono cae un punto, para una resolución dada.
     *
     * <p>El identificador es {@code resolución:columna:fila}, texto y no un
     * número compuesto: se lee en un log y en una fila de la base sin
     * descifrarlo, y no hay que documentar cómo se empaquetan tres valores en
     * uno. Se indexa igual de bien.
     */
    public static String indice(double latitud, double longitud, ResolucionHexagonal resolucion) {
        Objects.requireNonNull(resolucion, "resolucion");
        exigirCoordenadaValida(latitud, longitud);

        double lado = resolucion.ladoEnGrados();

        // Al plano: la longitud se comprime por el coseno para que el hexágono
        // salga regular sobre el terreno y no solo sobre la pantalla.
        double x = longitud * COSENO_DE_REFERENCIA;
        double y = latitud;

        // Axiales de hexágono con punta arriba.
        double q = (RAIZ_DE_TRES / 3.0 * x - y / 3.0) / lado;
        double r = (2.0 / 3.0 * y) / lado;

        return resolucion.nivel() + ":" + redondeoAxial(q, r);
    }

    /**
     * El centro del hexágono, para poder dibujarlo. Es la operación inversa de
     * {@link #indice}: se necesita porque la base guarda el identificador, no la
     * geometría — almacenar el polígono de cada hexágono repetiría el mismo dato
     * en cada fila y dejaría dos verdades que pueden discrepar.
     */
    public static double[] centro(String indice) {
        String[] partes = Objects.requireNonNull(indice, "indice").split(":");
        if (partes.length != 3) {
            throw new IllegalArgumentException("Índice hexagonal mal formado: " + indice);
        }
        ResolucionHexagonal resolucion = ResolucionHexagonal.deNivel(Integer.parseInt(partes[0]));
        double lado = resolucion.ladoEnGrados();
        int columna = Integer.parseInt(partes[1]);
        int fila = Integer.parseInt(partes[2]);

        double x = lado * (RAIZ_DE_TRES * columna + RAIZ_DE_TRES / 2.0 * fila);
        double y = lado * (3.0 / 2.0 * fila);

        return new double[] {y, x / COSENO_DE_REFERENCIA};
    }

    /**
     * Los seis vértices del hexágono, en orden, para pintarlo como polígono.
     * Devuelve pares latitud-longitud; el primero no se repite al final, eso lo
     * cierra quien construya la geometría.
     */
    public static double[][] vertices(String indice) {
        double[] centro = centro(indice);
        ResolucionHexagonal resolucion =
                ResolucionHexagonal.deNivel(Integer.parseInt(indice.split(":")[0]));
        double lado = resolucion.ladoEnGrados();

        double[][] esquinas = new double[6][2];
        for (int i = 0; i < 6; i++) {
            // Punta arriba: el primer vértice mira al norte.
            double angulo = Math.toRadians(60.0 * i - 90.0);
            double dy = lado * Math.sin(angulo);
            double dx = lado * Math.cos(angulo);
            esquinas[i][0] = centro[0] + dy;
            esquinas[i][1] = centro[1] + dx / COSENO_DE_REFERENCIA;
        }
        return esquinas;
    }

    /**
     * Redondeo en coordenadas cúbicas. Redondear q y r por separado deja huecos
     * y solapes en las fronteras —un punto acabaría en dos hexágonos o en
     * ninguno—, así que se pasa a las tres coordenadas cúbicas, que suman cero,
     * y se corrige la que más se desvió.
     */
    private static String redondeoAxial(double q, double r) {
        double s = -q - r;
        long rq = Math.round(q);
        long rr = Math.round(r);
        long rs = Math.round(s);

        double difQ = Math.abs(rq - q);
        double difR = Math.abs(rr - r);
        double difS = Math.abs(rs - s);

        if (difQ > difR && difQ > difS) {
            rq = -rr - rs;
        } else if (difR > difS) {
            rr = -rq - rs;
        }
        return rq + ":" + rr;
    }

    /**
     * Valida la coordenada antes de indexarla.
     *
     * <p>La comprobación de finitud va <strong>primero y aparte</strong>: un
     * {@code NaN} pasa cualquier comparación de rango —{@code NaN < -90} y
     * {@code NaN > 90} son las dos falsas— y llegaría hasta {@code Math.round},
     * que lo convierte en cero. El municipio acabaría en el hexágono
     * {@code 0:0}, que está en el golfo de Guinea, sin un solo error por medio.
     */
    private static void exigirCoordenadaValida(double latitud, double longitud) {
        if (!Double.isFinite(latitud) || !Double.isFinite(longitud)) {
            throw new IllegalArgumentException(
                    "Coordenada no utilizable: latitud " + latitud + ", longitud " + longitud);
        }
        if (latitud < -90 || latitud > 90) {
            throw new IllegalArgumentException("Latitud fuera de rango: " + latitud);
        }
        if (longitud < -180 || longitud > 180) {
            throw new IllegalArgumentException("Longitud fuera de rango: " + longitud);
        }
    }
}
