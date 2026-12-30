package com.ideario.banco.quality.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class CoherenciaTerritorialDeterministaTest {

    private final CoherenciaTerritorialDeterminista capacidad =
            new CoherenciaTerritorialDeterminista();

    @Test
    void unaUbicacionCompletaYCoherenteNoProduceHallazgos() {
        ProyectoParaRevision.Ubicacion ubicacion = new ProyectoParaRevision.Ubicacion(
                0,
                20L,
                new BigDecimal("11.240000"),
                new BigDecimal("-74.210000"),
                true);

        assertThat(capacidad.capacidad()).isEqualTo(Capacidad.COHERENCIA_TERRITORIAL);
        assertThat(capacidad.revisar(ProyectoParaRevisionTestFactory.proyecto(
                20L, List.of(), List.of(ubicacion))))
                .isEmpty();
    }

    @Test
    void noInventaUnaComprobacionCuandoNoHayGeometriaMunicipalOficial() {
        ProyectoParaRevision.Ubicacion ubicacion = new ProyectoParaRevision.Ubicacion(
                0,
                20L,
                new BigDecimal("11.240000"),
                new BigDecimal("-74.210000"),
                null);

        assertThat(capacidad.revisar(ProyectoParaRevisionTestFactory.proyecto(
                20L, List.of(), List.of(ubicacion))))
                .isEmpty();
    }

    @Test
    void informaCadaContradiccionTerritorialObservableSinBloquearElEnvio() {
        ProyectoParaRevision.Ubicacion municipioSinPunto =
                new ProyectoParaRevision.Ubicacion(0, 20L, null, null, null);
        ProyectoParaRevision.Ubicacion puntoSinMunicipio =
                new ProyectoParaRevision.Ubicacion(
                        1,
                        null,
                        new BigDecimal("11.240000"),
                        new BigDecimal("-74.210000"),
                        null);
        ProyectoParaRevision.Ubicacion puntoFuera =
                new ProyectoParaRevision.Ubicacion(
                        2,
                        30L,
                        new BigDecimal("11.000000"),
                        new BigDecimal("-73.000000"),
                        false);

        assertThat(capacidad.revisar(ProyectoParaRevisionTestFactory.proyecto(
                99L,
                List.of(),
                List.of(municipioSinPunto, puntoSinMunicipio, puntoFuera))))
                .containsExactly(
                        hallazgo("20", "Municipio 20",
                                "Ubica este municipio con una latitud y una longitud exactas."),
                        hallazgo("1", "Ubicación sin municipio",
                                "Selecciona el municipio al que pertenece este punto."),
                        hallazgo("30", "Municipio 30",
                                "Corrige el punto porque está fuera del municipio seleccionado."),
                        hallazgo("99", "Municipio principal",
                                "Incluye el municipio principal entre las ubicaciones del proyecto."));
    }

    @Test
    void elFallbackDelMunicipioPrincipalSoloInformaQueFaltaElPunto() {
        assertThat(capacidad.revisar(ProyectoParaRevisionTestFactory.proyecto(
                99L, List.of(), List.of())))
                .containsExactly(hallazgo(
                        "99",
                        "Municipio principal",
                        "Ubica el municipio principal con una latitud y una longitud exactas."));
    }

    private static Hallazgo hallazgo(String id, String nombre, String queHacer) {
        return Hallazgo.de(
                new ElementoRevisado(TipoDeElementoRevisado.UBICACION, id, nombre),
                GravedadDelHallazgo.CONVIENE_CORREGIR,
                queHacer);
    }
}
