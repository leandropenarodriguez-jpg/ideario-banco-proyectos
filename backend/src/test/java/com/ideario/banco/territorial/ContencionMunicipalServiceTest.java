package com.ideario.banco.territorial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.geo.service.MunicipioService;
import com.ideario.banco.territorial.config.GeometriaMunicipal;
import com.ideario.banco.territorial.service.ContencionMunicipalService;
import com.ideario.banco.territorial.service.ContencionMunicipalService.PuntoDeclarado;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * El veredicto de contención, con la banda de tolerancia.
 *
 * <p>Lo que de verdad se comprueba aquí es la asimetría: acusar solo cuando se
 * puede sostener, y callar en cuanto la duda pueda ser nuestra.
 */
class ContencionMunicipalServiceTest {

    private static final long BARRANQUILLA = 1L;
    private static final long SANTA_MARTA = 2L;

    private ContencionMunicipalService servicio;
    private MunicipioService municipios;

    @BeforeEach
    void preparar() {
        municipios = Mockito.mock(MunicipioService.class);
        when(municipios.codigosDanePorId(anyCollection()))
                .thenReturn(Map.of(BARRANQUILLA, "08001", SANTA_MARTA, "47001"));
        servicio = new ContencionMunicipalService(
                new GeometriaMunicipal(new ObjectMapper()), municipios);
    }

    @Test
    @DisplayName("Un punto en el centro de su municipio da veredicto positivo")
    void puntoDentro() {
        Map<Long, Boolean> veredictos = servicio.resolver(List.of(
                punto(BARRANQUILLA, 10.977961, -74.815546)));

        assertThat(veredictos).containsEntry(BARRANQUILLA, true);
    }

    /**
     * El caso que da sentido al bloque: el autor eligió un municipio y puso el
     * punto en otro, a más de cien kilómetros.
     */
    @Test
    @DisplayName("Un punto en otro municipio da veredicto negativo")
    void puntoFuera() {
        Map<Long, Boolean> veredictos = servicio.resolver(List.of(
                punto(SANTA_MARTA, 10.977961, -74.815546)));

        assertThat(veredictos).containsEntry(SANTA_MARTA, false);
    }

    /**
     * La prueba que impide la acusación falsa. Un punto a menos de la banda de
     * tolerancia del borde no recibe veredicto: a esa distancia no se puede
     * distinguir el error del autor del desplazamiento que introdujo nuestra
     * propia simplificación.
     */
    @Test
    @DisplayName("Un punto pegado al borde no recibe veredicto, ni a favor ni en contra")
    void puntoEnLaBandaDeTolerancia() {
        double[] borde = puntoPegadoAlBordeDeBarranquilla();

        Map<Long, Boolean> veredictos = servicio.resolver(List.of(
                punto(BARRANQUILLA, borde[0], borde[1])));

        assertThat(veredictos).doesNotContainKey(BARRANQUILLA);
    }

    @Test
    @DisplayName("Una coordenada no finita no produce veredicto")
    void coordenadaNoFinita() {
        PuntoDeclarado invalido = new PuntoDeclarado(
                BARRANQUILLA, null, BigDecimal.valueOf(-74.8));

        assertThat(servicio.resolver(List.of(invalido))).isEmpty();
    }

    @Test
    @DisplayName("Un municipio que no está en el catálogo no produce veredicto")
    void municipioFueraDelCatalogo() {
        when(municipios.codigosDanePorId(anyCollection())).thenReturn(Map.of());

        assertThat(servicio.resolver(List.of(punto(BARRANQUILLA, 10.97, -74.81)))).isEmpty();
    }

    @Test
    @DisplayName("Sin ubicaciones no se consulta nada")
    void sinUbicaciones() {
        assertThat(servicio.resolver(List.of())).isEmpty();
        assertThat(servicio.resolver(null)).isEmpty();
    }

    @Test
    @DisplayName("Resuelve varias ubicaciones en una sola consulta al catálogo")
    void resuelveEnLote() {
        Map<Long, Boolean> veredictos = servicio.resolver(List.of(
                punto(BARRANQUILLA, 10.977961, -74.815546),
                punto(SANTA_MARTA, 10.977961, -74.815546)));

        assertThat(veredictos).containsEntry(BARRANQUILLA, true)
                .containsEntry(SANTA_MARTA, false);
        Mockito.verify(municipios, Mockito.times(1)).codigosDanePorId(anyCollection());
    }

    /**
     * Busca un punto a menos de la tolerancia del borde de Barranquilla,
     * caminando hacia el norte desde el centro hasta que la distancia al
     * contorno baja de la banda. Se calcula y no se escribe a mano: una
     * coordenada fija dejaría de estar en la banda en cuanto se regenerase la
     * geometría, y la prueba pasaría por el motivo equivocado.
     */
    private double[] puntoPegadoAlBordeDeBarranquilla() {
        GeometriaMunicipal geometria = new GeometriaMunicipal(new ObjectMapper());
        double toleranciaEnGrados =
                ContencionMunicipalService.TOLERANCIA_METROS / 111_320.0;
        for (double latitud = 10.977961; latitud < 11.20; latitud += 0.0005) {
            double distancia = geometria
                    .distanciaAlBorde("08001", latitud, -74.815546).orElseThrow();
            if (distancia < toleranciaEnGrados) {
                return new double[] {latitud, -74.815546};
            }
        }
        throw new IllegalStateException(
                "No se encontró ningún punto dentro de la banda de tolerancia");
    }

    private static PuntoDeclarado punto(long municipioId, double latitud, double longitud) {
        return new PuntoDeclarado(
                municipioId, BigDecimal.valueOf(latitud), BigDecimal.valueOf(longitud));
    }
}
