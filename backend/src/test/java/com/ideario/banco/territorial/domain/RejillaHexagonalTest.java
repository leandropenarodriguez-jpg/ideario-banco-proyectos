package com.ideario.banco.territorial.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Lo que tiene que cumplir la rejilla para que el mapa de calor no mienta.
 *
 * <p>Un mapa de calor es una afirmación sobre cuántos proyectos hay en un sitio.
 * Si la rejilla deja huecos, unos proyectos desaparecen de la cuenta; si solapa,
 * otros se cuentan dos veces. Las dos cosas producen una mancha que parece
 * correcta y no lo es, que es peor que no dibujarla.
 */
class RejillaHexagonalTest {

    /** Santa Marta, un punto real del territorio sembrado. */
    private static final double LAT_SANTA_MARTA = 11.204682;
    private static final double LON_SANTA_MARTA = -74.199825;

    @Test
    void unMismoPuntoSiempreCaeEnElMismoHexagono() {
        String primero = RejillaHexagonal.indice(
                LAT_SANTA_MARTA, LON_SANTA_MARTA, ResolucionHexagonal.MUNICIPAL);
        String segundo = RejillaHexagonal.indice(
                LAT_SANTA_MARTA, LON_SANTA_MARTA, ResolucionHexagonal.MUNICIPAL);

        assertThat(primero).isEqualTo(segundo);
    }

    /**
     * El índice lleva la resolución dentro, así que dos niveles nunca comparten
     * identificador. Sin eso, agrupar por índice mezclaría hexágonos de tamaños
     * distintos en el mismo recuento.
     */
    @Test
    void cadaResolucionProduceIndicesQueNoSeConfundenConLosDeOtra() {
        Set<String> indices = new HashSet<>();
        for (ResolucionHexagonal resolucion : ResolucionHexagonal.values()) {
            indices.add(RejillaHexagonal.indice(LAT_SANTA_MARTA, LON_SANTA_MARTA, resolucion));
        }

        assertThat(indices).hasSize(ResolucionHexagonal.values().length);
    }

    /**
     * La prueba que de verdad importa: se recorre el territorio entero punto a
     * punto y se comprueba que <strong>cada uno cae en exactamente un
     * hexágono</strong>, y que el hexágono que le toca es el que tiene el centro
     * más cerca. Eso es justo lo que garantiza que no haya ni huecos ni solapes.
     */
    @Test
    void todoPuntoDelCaribeCaeEnElHexagonoDeCentroMasCercano() {
        ResolucionHexagonal resolucion = ResolucionHexagonal.DEPARTAMENTAL;
        int comprobados = 0;

        for (double lat = 7.5; lat <= 13.3; lat += 0.31) {
            for (double lon = -81.5; lon <= -72.3; lon += 0.47) {
                String indice = RejillaHexagonal.indice(lat, lon, resolucion);
                double[] centro = RejillaHexagonal.centro(indice);
                double distanciaAsignada = distancia(lat, lon, centro[0], centro[1]);

                // Ningún vecino puede tener el centro más cerca. Se comprueba
                // contra los hexágonos de alrededor desplazando el punto.
                double paso = resolucion.ladoEnGrados();
                for (double dLat = -paso; dLat <= paso; dLat += paso) {
                    for (double dLon = -paso; dLon <= paso; dLon += paso) {
                        if (dLat == 0 && dLon == 0) {
                            continue;
                        }
                        double[] otro = RejillaHexagonal.centro(
                                RejillaHexagonal.indice(lat + dLat, lon + dLon, resolucion));
                        double distanciaOtro = distancia(lat, lon, otro[0], otro[1]);
                        // Margen de 1e-9 para el redondeo de coma flotante.
                        assertThat(distanciaOtro)
                                .as("punto (%.3f, %.3f) tiene un centro más cerca que el suyo", lat, lon)
                                .isGreaterThan(distanciaAsignada - 1e-9);
                    }
                }
                comprobados++;
            }
        }

        assertThat(comprobados).isGreaterThan(300);
    }

    /** Un hexágono se dibuja con seis vértices, y el centro cae dentro de ellos. */
    @Test
    void elHexagonoTieneSeisVerticesAlrededorDeSuCentro() {
        String indice = RejillaHexagonal.indice(
                LAT_SANTA_MARTA, LON_SANTA_MARTA, ResolucionHexagonal.MUNICIPAL);
        double[] centro = RejillaHexagonal.centro(indice);
        double[][] vertices = RejillaHexagonal.vertices(indice);

        assertThat(vertices.length).isEqualTo(6);

        double lado = ResolucionHexagonal.MUNICIPAL.ladoEnGrados();
        for (double[] vertice : vertices) {
            double d = distancia(centro[0], centro[1], vertice[0], vertice[1]);
            // Todos equidistan del centro: eso es lo que lo hace regular.
            assertThat(d).isCloseTo(lado, org.assertj.core.data.Offset.offset(lado * 0.02));
        }
    }

    /** Alejarse mucho no es un error: se acota al hexágono más grande. */
    @Test
    void elZoomFueraDeRangoSeAcotaEnVezDeReventar() {
        assertThat(ResolucionHexagonal.paraZoom(0)).isEqualTo(ResolucionHexagonal.REGIONAL);
        assertThat(ResolucionHexagonal.paraZoom(-3)).isEqualTo(ResolucionHexagonal.REGIONAL);
        assertThat(ResolucionHexagonal.paraZoom(22)).isEqualTo(ResolucionHexagonal.DETALLE);
    }

    @Test
    void laRejillaSoloSeSubdivideCuandoLasGotasCabenSinSolaparse() {
        assertThat(ResolucionHexagonal.paraZoom(6.5)).isEqualTo(ResolucionHexagonal.REGIONAL);
        assertThat(ResolucionHexagonal.paraZoom(8)).isEqualTo(ResolucionHexagonal.DEPARTAMENTAL);
        assertThat(ResolucionHexagonal.paraZoom(10)).isEqualTo(ResolucionHexagonal.MUNICIPAL);
        assertThat(ResolucionHexagonal.paraZoom(12)).isEqualTo(ResolucionHexagonal.DETALLE);
    }

    @Test
    void unaCoordenadaImposibleSeRechaza() {
        assertThatThrownBy(() -> RejillaHexagonal.indice(95, 0, ResolucionHexagonal.REGIONAL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Latitud");

        assertThatThrownBy(() -> RejillaHexagonal.indice(10, 200, ResolucionHexagonal.REGIONAL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Longitud");
    }

    /**
     * El tamaño declarado tiene que corresponderse con el territorio real: el
     * hexágono regional debe dejar del orden de veinte celdas a lo ancho del
     * Caribe, que es el criterio con el que se eligió.
     */
    @Test
    void elHexagonoRegionalDejaUnaVeintenaDeCeldasALoAnchoDelCaribe() {
        double anchoDelCaribeEnKm = 1035.0;
        double celdas = anchoDelCaribeEnKm / (ResolucionHexagonal.REGIONAL.ladoEnKilometros() * 1.5);

        assertThat(celdas).isBetween(10.0, 30.0);
    }

    private static double distancia(double lat1, double lon1, double lat2, double lon2) {
        double dLat = lat1 - lat2;
        double dLon = (lon1 - lon2) * Math.cos(Math.toRadians(10.4));
        return Math.sqrt(dLat * dLat + dLon * dLon);
    }
}
