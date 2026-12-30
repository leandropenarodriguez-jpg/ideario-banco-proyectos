package com.ideario.banco.territorial.domain;

/**
 * Tamaños de hexágono disponibles, de más grande a más pequeño.
 *
 * <h2>De dónde salen estas cifras</h2>
 *
 * No son redondas por gusto: se eligieron midiendo el territorio que hay
 * sembrado. El Caribe colombiano ocupa unos <strong>665 km de norte a sur y
 * 1.035 km de este a oeste</strong> (6,0° × 9,5° a la latitud de referencia), y
 * el departamento más pequeño, Atlántico, ronda los 3.400 km².
 *
 * <p>De ahí salen las dos condiciones que tenía que cumplir la escalera:
 *
 * <ul>
 *   <li><strong>Arriba</strong> —mirando el Caribe entero— el hexágono más
 *       grande tiene que dejar unas veinte celdas de ancho. Menos convierte el
 *       mapa en cuatro manchas que no dicen dónde está la concentración; más lo
 *       vuelve ruido de puntos sueltos.
 *   <li><strong>Abajo</strong> —dentro de un departamento pequeño— el hexágono
 *       más fino tiene que dejar del orden de un centenar de celdas dentro de
 *       Atlántico. Si no, acercarse no revela nada nuevo y el zoom deja de
 *       tener sentido.
 * </ul>
 *
 * Cada nivel divide el lado anterior por dos y medio: menos que eso obliga a
 * demasiados saltos para cruzar el rango, y más hace que la mancha cambie de
 * golpe al acercar, que se lee como un fallo.
 *
 * <p>La conversión a grados usa <strong>111,32 km por grado de latitud</strong>,
 * el valor medio del meridiano. La corrección este-oeste no va aquí: la aplica
 * {@link RejillaHexagonal} con el coseno de la latitud de referencia.
 */
public enum ResolucionHexagonal {

    /** ~50 km de lado. El Caribe entero cabe en unas 20 celdas de ancho. */
    REGIONAL(0, 50.0),

    /** ~20 km. Un departamento grande se lee por zonas. */
    DEPARTAMENTAL(1, 20.0),

    /** ~8 km. Distingue municipios vecinos dentro de un departamento. */
    MUNICIPAL(2, 8.0),

    /** ~3 km. Unas 130 celdas dentro de Atlántico; el fondo del zoom útil. */
    DETALLE(3, 3.0);

    /** Kilómetros por grado de latitud, valor medio del meridiano terrestre. */
    private static final double KM_POR_GRADO = 111.32;

    private final int nivel;
    private final double ladoEnKilometros;

    ResolucionHexagonal(int nivel, double ladoEnKilometros) {
        this.nivel = nivel;
        this.ladoEnKilometros = ladoEnKilometros;
    }

    public int nivel() {
        return nivel;
    }

    public double ladoEnKilometros() {
        return ladoEnKilometros;
    }

    public double ladoEnGrados() {
        return ladoEnKilometros / KM_POR_GRADO;
    }

    /**
     * Qué resolución corresponde a un nivel de zoom del mapa.
     *
     * <p>Los cortes dejan al menos unos cincuenta píxeles entre centros en el
     * instante del relevo. Así la rejilla se subdivide solo cuando sus gotas de
     * 36 × 46 px caben sin solaparse: 50 km desde 6,5; 20 km desde 8; 8 km
     * desde 10 y 3 km desde 12. Un zoom fuera de rango <strong>no es un
     * error</strong>: se acota
     * al extremo más cercano, porque el usuario tiene derecho a alejarse todo lo
     * que quiera y el mapa debe seguir respondiendo algo razonable.
     */
    public static ResolucionHexagonal paraZoom(double zoom) {
        if (zoom < 8.0) {
            return REGIONAL;
        }
        if (zoom < 10.0) {
            return DEPARTAMENTAL;
        }
        if (zoom < 12.0) {
            return MUNICIPAL;
        }
        return DETALLE;
    }

    public static ResolucionHexagonal deNivel(int nivel) {
        for (ResolucionHexagonal resolucion : values()) {
            if (resolucion.nivel == nivel) {
                return resolucion;
            }
        }
        throw new IllegalArgumentException("No existe la resolución de nivel " + nivel);
    }
}
