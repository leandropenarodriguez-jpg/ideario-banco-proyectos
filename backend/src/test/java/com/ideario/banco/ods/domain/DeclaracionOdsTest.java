package com.ideario.banco.ods.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class DeclaracionOdsTest {

    @Test
    void admiteNingunOdsOTodosLosDelCatalogo() {
        assertThat(new DeclaracionOds(List.of()).contribuciones()).isEmpty();

        var contribuciones = java.util.stream.IntStream.rangeClosed(1, 17)
                .mapToObj(numero -> contribucion(numero, false))
                .toList();

        assertThat(new DeclaracionOds(contribuciones).contribuciones()).hasSize(17);
    }

    @Test
    void unOdsNoPuedeAparecerDosVeces() {
        assertThatThrownBy(() -> declaracion(
                contribucion(4, true), contribucion(4, false)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dos veces");
    }

    @Test
    void normalizaLaExplicacionYConservaUnaCopiaInmutable() {
        var entradas = new java.util.ArrayList<>(List.of(
                new DeclaracionOds.Contribucion((short) 4, true, "  Mejora la educación.  ")));

        DeclaracionOds declaracion = new DeclaracionOds(entradas);
        entradas.clear();

        assertThat(declaracion.contribuciones()).hasSize(1);
        assertThat(declaracion.contribuciones().getFirst().contribucion())
                .isEqualTo("Mejora la educación.");
        assertThatThrownBy(() -> declaracion.contribuciones().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rechazaCatalogoYTextoFueraDeRango() {
        assertThatThrownBy(() -> new DeclaracionOds.Contribucion(
                (short) 0, true, "Explicación"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DeclaracionOds.Contribucion(
                (short) 18, true, "Explicación"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DeclaracionOds.Contribucion(
                (short) 1, true, " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DeclaracionOds.Contribucion(
                (short) 1, true, "x".repeat(2001)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DeclaracionOds declaracion(DeclaracionOds.Contribucion... contribuciones) {
        return new DeclaracionOds(List.of(contribuciones));
    }

    private static DeclaracionOds.Contribucion contribucion(int numero, boolean principal) {
        return new DeclaracionOds.Contribucion(
                (short) numero, principal, "Contribución demostrable al objetivo " + numero);
    }
}
