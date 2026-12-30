package com.ideario.banco.quality.domain;

import com.ideario.banco.shared.error.ValidationError;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Fotografía inmutable que comparten todas las comprobaciones.
 *
 * <p>Puede representar datos incompletos o incoherentes a propósito: es la
 * entrada de una revisión, no una orden de escritura. Las invariantes de las
 * entidades siguen protegiendo lo nuevo; esta fotografía también debe poder
 * explicar una fila histórica o dañada sin negarse a construirla.
 */
public record ProyectoParaRevision(
        Long id,
        Long propietarioId,
        String codigo,
        String titulo,
        Long municipioPrincipalId,
        List<ValidationError> camposFaltantes,
        Cadena cadena,
        List<Ubicacion> ubicaciones,
        List<ProyectoPublicado> proyectosPublicadosComparables) {

    public ProyectoParaRevision {
        id = Objects.requireNonNull(id, "id");
        propietarioId = Objects.requireNonNull(propietarioId, "propietarioId");
        codigo = Objects.requireNonNull(codigo, "codigo");
        camposFaltantes = List.copyOf(camposFaltantes == null ? List.of() : camposFaltantes);
        cadena = Objects.requireNonNull(cadena, "cadena");
        ubicaciones = List.copyOf(ubicaciones == null ? List.of() : ubicaciones);
        proyectosPublicadosComparables = List.copyOf(
                proyectosPublicadosComparables == null
                        ? List.of() : proyectosPublicadosComparables);
    }

    public record Cadena(
            boolean declarada,
            List<Causa> causas,
            List<Objetivo> objetivos,
            List<Producto> productos,
            List<Actividad> actividades,
            List<Indicador> indicadores) {

        public Cadena {
            causas = copia(causas);
            objetivos = copia(objetivos);
            productos = copia(productos);
            actividades = copia(actividades);
            indicadores = copia(indicadores);
        }

        private static <T> List<T> copia(List<T> valores) {
            return List.copyOf(valores == null ? List.of() : valores);
        }
    }

    public record Causa(int indice, String descripcion, Integer indiceDeLaCausaPadre) {
        public boolean esDirecta() {
            return indiceDeLaCausaPadre == null;
        }
    }

    public record Objetivo(int indice, String descripcion, Integer indiceDeLaCausa) {
    }

    public record Producto(int indice, String nombre, Integer indiceDelObjetivo) {
    }

    public record Actividad(int indice, String nombre, Integer indiceDelProducto) {
    }

    public enum TipoDeIndicador {
        PRODUCTO,
        GESTION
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
    }

    /**
     * {@code puntoDentroDelMunicipio} queda nulo mientras no exista geometría
     * municipal oficial; false solo puede venir de una comprobación geométrica
     * real, nunca de aproximar el municipio por su centroide.
     */
    public record Ubicacion(
            int indice,
            Long municipioId,
            BigDecimal latitud,
            BigDecimal longitud,
            Boolean puntoDentroDelMunicipio) {

        public boolean tienePunto() {
            return latitud != null && longitud != null;
        }
    }

    public record ProyectoPublicado(
            String codigo, String titulo, String enlace, int porcentajeParecido) {
        public ProyectoPublicado {
            codigo = Objects.requireNonNull(codigo, "codigo");
            titulo = Objects.requireNonNull(titulo, "titulo");
            enlace = Objects.requireNonNull(enlace, "enlace");
            if (porcentajeParecido < 1 || porcentajeParecido > 100) {
                throw new IllegalArgumentException(
                        "El porcentaje del proyecto comparable debe estar entre 1 y 100");
            }
        }
    }
}
