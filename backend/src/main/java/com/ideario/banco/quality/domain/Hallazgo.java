package com.ideario.banco.quality.domain;

import java.util.Objects;

/** Resultado accionable de una comprobación determinista. */
public record Hallazgo(
        ElementoRevisado elemento,
        GravedadDelHallazgo gravedad,
        String queHacer,
        Integer porcentajeParecido,
        String enlace) {

    public Hallazgo {
        elemento = Objects.requireNonNull(elemento, "elemento");
        gravedad = Objects.requireNonNull(gravedad, "gravedad");
        queHacer = textoExigido(queHacer, "queHacer");
        if (porcentajeParecido != null && (porcentajeParecido < 0 || porcentajeParecido > 100)) {
            throw new IllegalArgumentException("El porcentaje de parecido debe estar entre 0 y 100");
        }
        enlace = textoOpcional(enlace);
        if ((porcentajeParecido == null) != (enlace == null)) {
            throw new IllegalArgumentException(
                    "El parecido publicado necesita porcentaje y enlace juntos");
        }
    }

    public static Hallazgo de(
            ElementoRevisado elemento, GravedadDelHallazgo gravedad, String queHacer) {
        return new Hallazgo(elemento, gravedad, queHacer, null, null);
    }

    public static Hallazgo parecido(
            ElementoRevisado elemento, String queHacer, int porcentaje, String enlace) {
        return new Hallazgo(
                elemento, GravedadDelHallazgo.INFORMATIVO, queHacer, porcentaje, enlace);
    }

    private static String textoExigido(String valor, String campo) {
        String limpio = valor == null ? "" : valor.strip();
        if (limpio.isEmpty()) {
            throw new IllegalArgumentException("El campo " + campo + " es obligatorio");
        }
        if (limpio.indexOf('\n') >= 0 || limpio.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("La acción del hallazgo debe ser una sola frase");
        }
        return limpio;
    }

    private static String textoOpcional(String valor) {
        String limpio = valor == null ? null : valor.strip();
        return limpio == null || limpio.isEmpty() ? null : limpio;
    }
}
