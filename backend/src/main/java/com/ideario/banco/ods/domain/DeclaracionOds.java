package com.ideario.banco.ods.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Contenido completo de una versión de la declaración ODS. */
public record DeclaracionOds(List<Contribucion> contribuciones) {

    public DeclaracionOds {
        contribuciones = contribuciones == null ? List.of() : List.copyOf(contribuciones);
        var numeros = new HashSet<Short>();
        if (contribuciones.stream().map(Contribucion::numeroOds).anyMatch(numero -> !numeros.add(numero))) {
            throw new IllegalArgumentException("Un ODS no se puede declarar dos veces");
        }
    }

    public record Contribucion(short numeroOds, boolean principal, String contribucion) {

        public Contribucion {
            if (numeroOds < 1 || numeroOds > 17) {
                throw new IllegalArgumentException("El número de ODS debe estar entre 1 y 17");
            }
            Objects.requireNonNull(contribucion, "contribucion");
            contribucion = contribucion.strip();
            if (contribucion.isEmpty()) {
                throw new IllegalArgumentException("La contribución a un ODS no puede estar vacía");
            }
            if (contribucion.length() > 2000) {
                throw new IllegalArgumentException("La contribución a un ODS admite hasta 2000 caracteres");
            }
        }
    }
}
