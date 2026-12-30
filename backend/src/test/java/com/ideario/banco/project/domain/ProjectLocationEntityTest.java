package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * El punto de una ubicación es opcional, pero no es negociable que esté
 * completo: una latitud sin longitud no sitúa nada y el mapa tendría que
 * decidir qué hacer con el hueco.
 */
class ProjectLocationEntityTest {

    private static final BigDecimal LATITUD = new BigDecimal("10.963889");
    private static final BigDecimal LONGITUD = new BigDecimal("-74.796387");

    @Test
    void unaUbicacionNaceSinPuntoYEsoEsValido() {
        ProjectLocationEntity ubicacion = ubicacionDePrueba();

        assertThat(ubicacion.getLatitude()).isNull();
        assertThat(ubicacion.getLongitude()).isNull();
    }

    @Test
    void situarEnFijaLasDosCoordenadas() {
        ProjectLocationEntity ubicacion = ubicacionDePrueba();

        ubicacion.situarEn(LATITUD, LONGITUD);

        assertThat(ubicacion.getLatitude()).isEqualByComparingTo(LATITUD);
        assertThat(ubicacion.getLongitude()).isEqualByComparingTo(LONGITUD);
    }

    @Test
    void unaUbicacionSituadaSePuedeDejarSinSituar() {
        ProjectLocationEntity ubicacion = ubicacionDePrueba();
        ubicacion.situarEn(LATITUD, LONGITUD);

        ubicacion.situarEn(null, null);

        assertThat(ubicacion.getLatitude()).isNull();
        assertThat(ubicacion.getLongitude()).isNull();
    }

    @Test
    void mediaCoordenadaNoSeAdmite() {
        ProjectLocationEntity ubicacion = ubicacionDePrueba();

        assertThatThrownBy(() -> ubicacion.situarEn(LATITUD, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("latitud y longitud");

        assertThatThrownBy(() -> ubicacion.situarEn(null, LONGITUD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("latitud y longitud");
    }

    @Test
    void unaCoordenadaFueraDelPlanetaNoSeAdmite() {
        ProjectLocationEntity ubicacion = ubicacionDePrueba();

        assertThatThrownBy(() -> ubicacion.situarEn(new BigDecimal("91"), LONGITUD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("latitud");

        assertThatThrownBy(() -> ubicacion.situarEn(LATITUD, new BigDecimal("-181")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("longitud");
    }

    /**
     * El fallo se impone antes de tocar la base: si `situarEn` dejara pasar el
     * par incompleto, el error llegaría del CHECK al guardar y no diría qué
     * ubicación ni qué campo lo provocó.
     */
    @Test
    void unPuntoRechazadoNoDejaLaUbicacionAMedias() {
        ProjectLocationEntity ubicacion = ubicacionDePrueba();
        ubicacion.situarEn(LATITUD, LONGITUD);

        assertThatThrownBy(() -> ubicacion.situarEn(new BigDecimal("120"), LONGITUD))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(ubicacion.getLatitude()).isEqualByComparingTo(LATITUD);
        assertThat(ubicacion.getLongitude()).isEqualByComparingTo(LONGITUD);
    }

    private static ProjectLocationEntity ubicacionDePrueba() {
        return new ProjectLocationEntity(ProjectEntity.crearBorrador("PRY-2026-0001", 2L), 3L);
    }
}
