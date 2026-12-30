package com.ideario.banco.valuechain.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Escalares estables de la cadena que consumen las comprobaciones deterministas.
 *
 * <p>Los localizadores son los mismos índices que expone el contrato editable.
 * Las filas se reemplazan completas y sus identificadores dejan de existir; un
 * hallazgo basado en ellos no podría llevar al control que el autor ve.
 */
public record DatosDeCadenaParaRevision(
        List<Causa> causas,
        List<Objetivo> objetivos,
        List<Producto> productos,
        List<Actividad> actividades,
        List<Indicador> indicadores) {

    public DatosDeCadenaParaRevision {
        causas = copia(causas);
        objetivos = copia(objetivos);
        productos = copia(productos);
        actividades = copia(actividades);
        indicadores = copia(indicadores);
    }

    private static <T> List<T> copia(List<T> valores) {
        return List.copyOf(valores == null ? List.of() : valores);
    }

    public record Causa(int indice, String descripcion, Integer indiceDeLaCausaPadre) {
        public Causa {
            exigirIndice(indice);
            descripcion = Objects.requireNonNull(descripcion, "descripcion");
        }
    }

    public record Objetivo(int indice, String descripcion, Integer indiceDeLaCausa) {
        public Objetivo {
            exigirIndice(indice);
            descripcion = Objects.requireNonNull(descripcion, "descripcion");
        }
    }

    public record Producto(int indice, String nombre, Integer indiceDelObjetivo) {
        public Producto {
            exigirIndice(indice);
            nombre = Objects.requireNonNull(nombre, "nombre");
        }
    }

    public record Actividad(int indice, String nombre, Integer indiceDelProducto) {
        public Actividad {
            exigirIndice(indice);
            nombre = Objects.requireNonNull(nombre, "nombre");
        }
    }

    public record Indicador(
            int indice,
            TipoDeIndicador tipo,
            String nombre,
            Integer indiceDelProducto,
            Integer indiceDeLaActividad,
            String unidad,
            BigDecimal lineaBase,
            BigDecimal meta) {

        public Indicador {
            exigirIndice(indice);
            tipo = Objects.requireNonNull(tipo, "tipo");
            nombre = Objects.requireNonNull(nombre, "nombre");
        }
    }

    private static void exigirIndice(int indice) {
        if (indice < 0) {
            throw new IllegalArgumentException("El índice de la cadena no puede ser negativo");
        }
    }
}
