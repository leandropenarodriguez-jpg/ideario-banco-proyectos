package com.ideario.banco.project.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Un lugar donde se aplica un proyecto, tal como lo declara su autor.
 *
 * <p>Es el dato de entrada del modelo multi-localización de MGA. La entidad
 * {@link ProjectLocationEntity} es la fila; esto es lo que llega para
 * construirla, y por eso no lleva identificador: las ubicaciones de un proyecto
 * se reemplazan en bloque, no se editan de una en una. Una ubicación no tiene
 * vida propia fuera de su proyecto —nadie la referencia, nadie la comparte— así
 * que darle un identificador estable al cliente solo abriría la puerta a
 * intentar modificar la de otro.
 *
 * <p><strong>La coordenada es opcional y no se rellena sola.</strong> Sin ella,
 * la lectura territorial usa el centroide del municipio, que es un dato oficial;
 * inventarle un punto a una ubicación que nadie situó pondría el proyecto en un
 * sitio donde no está, y en un mapa eso no se distingue de un dato verdadero.
 *
 * @param municipioId       municipio del catálogo DANE; obligatorio
 * @param centroPoblado     corregimiento o caserío, como texto de la ficha
 * @param resguardo         resguardo indígena, cuando aplica
 * @param poblacionAfectada si la población del lugar es la afectada por el
 *                          problema que el proyecto atiende
 * @param poblacionObjetivo si es la población a la que se dirige la intervención
 * @param latitud           punto exacto; va con la longitud o no va
 * @param longitud          punto exacto; va con la latitud o no va
 */
public record UbicacionDeProyecto(
        Long municipioId,
        String centroPoblado,
        String resguardo,
        boolean poblacionAfectada,
        boolean poblacionObjetivo,
        BigDecimal latitud,
        BigDecimal longitud) {

    public UbicacionDeProyecto {
        Objects.requireNonNull(municipioId, "municipioId");
        if ((latitud == null) != (longitud == null)) {
            throw new IllegalArgumentException(
                    "Una ubicación se sitúa con latitud y longitud, o con ninguna de las dos");
        }
        centroPoblado = limpiar(centroPoblado);
        resguardo = limpiar(resguardo);
    }

    public boolean estaSituada() {
        return latitud != null && longitud != null;
    }

    private static String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }
}
