package com.ideario.banco.project.api;

import com.ideario.banco.project.domain.FichaProyecto;
import com.ideario.banco.project.domain.UbicacionDeProyecto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Cuerpos de entrada del módulo.
 *
 * <p>No existen aquí {@code estado}, {@code codigo} ni {@code ownerId}: no se
 * ignoran, es que no hay forma de enviarlos. Un campo que no está en el DTO no
 * llega al dominio aunque el cliente lo mande.
 */
public final class SolicitudesDeProyecto {

    private SolicitudesDeProyecto() {
    }

    /** Alta del borrador: grupo académico obligatorio y profesor tutor opcional. */
    public record NuevoProyecto(
            @NotNull(message = "El grupo académico es obligatorio") Long grupoId,
            Long tutorId) {

        public NuevoProyecto(Long grupoId) {
            this(grupoId, null);
        }
    }

    /** Caja que envuelve Colombia continental y el archipiélago de San Andrés. */
    private static final String LATITUD_MINIMA = "-4.5";
    private static final String LATITUD_MAXIMA = "16.0";
    private static final String LONGITUD_MINIMA = "-82.5";
    private static final String LONGITUD_MAXIMA = "-66.5";

    /**
     * Un lugar donde se aplica el proyecto (modelo multi-localización de MGA).
     *
     * <p>El punto es opcional. Se valida el rango aquí además de en el dominio y
     * en el CHECK de la base porque un valor fuera de rango tiene que salir como
     * 400 con el campo señalado, no como un 500 de la base.
     */
    public record UbicacionEnviada(
            @NotNull(message = "El municipio de la ubicación es obligatorio") Long municipioId,
            @Size(max = 150, message = "El centro poblado admite hasta 150 caracteres")
            String centroPoblado,
            @Size(max = 150, message = "El resguardo admite hasta 150 caracteres")
            String resguardo,
            boolean poblacionAfectada,
            boolean poblacionObjetivo,
            @DecimalMin(value = "-90", message = "La latitud no es válida")
            @DecimalMax(value = "90", message = "La latitud no es válida") BigDecimal latitud,
            @DecimalMin(value = "-180", message = "La longitud no es válida")
            @DecimalMax(value = "180", message = "La longitud no es válida") BigDecimal longitud) {

        /**
         * Media coordenada no sitúa nada. La regla está también en el dominio y
         * en el CHECK de la base, pero comprobarla aquí es lo que hace que salga
         * como error de validación con su mensaje: dejada al dominio llega como
         * {@code IllegalArgumentException} sin traducir y el autor recibe un 500
         * por un dato suyo que puede corregir.
         */
        @AssertTrue(message = "Una ubicación se sitúa con latitud y longitud, o con ninguna")
        public boolean isCoordenadaCompleta() {
            return (latitud == null) == (longitud == null);
        }

        /**
         * El punto tiene que caer sobre Colombia. No se confía en que el
         * navegador ya lo haya comprobado: el cliente es un dato de entrada más
         * y quien llame a la API con curl no pasa por esa pantalla.
         *
         * <p>La caja envuelve el continente y el archipiélago de San Andrés; no
         * es la frontera, es un filtro de disparates. Su trabajo real es cazar
         * la latitud y la longitud cambiadas de sitio, que es el error más
         * frecuente al copiar coordenadas: al invertirlas, la latitud pasa a
         * valer unos −73 y en Colombia eso no existe. Sin esta comprobación el
         * proyecto se guarda en mitad del océano Índico y nadie se entera hasta
         * abrir el mapa.
         *
         * <p>Comprobar el polígono exacto del municipio sería lo siguiente, y
         * exige la geometría oficial cargada en la base: queda anotado, no
         * fingido.
         */
        @AssertTrue(message = "El punto cae fuera de Colombia: revisa la latitud y la longitud")
        public boolean isPuntoEnColombia() {
            if (latitud == null || longitud == null) {
                return true;
            }
            return dentroDe(latitud, LATITUD_MINIMA, LATITUD_MAXIMA)
                    && dentroDe(longitud, LONGITUD_MINIMA, LONGITUD_MAXIMA);
        }

        private static boolean dentroDe(BigDecimal valor, String minimo, String maximo) {
            return valor.compareTo(new BigDecimal(minimo)) >= 0
                    && valor.compareTo(new BigDecimal(maximo)) <= 0;
        }

        public UbicacionDeProyecto comoUbicacion() {
            return new UbicacionDeProyecto(
                    municipioId, centroPoblado, resguardo,
                    poblacionAfectada, poblacionObjetivo, latitud, longitud);
        }
    }

    /**
     * Ficha editable (Planeación §7.2, secciones A–D) más la sección F. El
     * consentimiento viaja aquí porque es parte de la ficha, no una operación
     * aparte.
     */
    public record FichaEnviada(
            @Size(max = 255, message = "El título admite hasta 255 caracteres") String titulo,
            Instant actualizadoEl,
            Long grupoId,
            Long categoriaId,
            Long tipoId,
            Long municipioId,
            String resumen,
            String planteamientoProblema,
            String justificacion,
            String objetivoGeneral,
            List<@NotBlank(message = "Un objetivo específico no puede ir vacío") String> objetivosEspecificos,
            String metodologia,
            String impacto,
            List<@NotBlank(message = "Una palabra clave no puede ir vacía") String> palabrasClave,
            @Min(value = 2000, message = "El año no es válido")
            @Max(value = 2100, message = "El año no es válido") Integer ano,
            boolean autorizaPublicacion,
            /**
             * Paso del formulario donde se quedó el autor. Es opcional: ausente
             * significa «no lo muevas», no «vuelve al principio». Un cliente que
             * no conozca el campo no puede así borrarle el marcador a nadie.
             */
            String pasoGuardado,
            /**
             * Lugares donde se aplica el proyecto. Ausente significa «no los
             * toques»; la lista vacía sí es una declaración y los deja en cero.
             * Así un cliente que no conozca el campo no borra la cobertura
             * territorial de nadie al guardar cualquier otra cosa.
             */
            List<@Valid UbicacionEnviada> ubicaciones,
            /**
             * Profesor tutor elegido por el estudiante para revisión. Nulo
             * conserva el tutor actual sin borrarlo.
             */
            Long tutorId,
            @Size(max = 200, message = "La comunidad admite hasta 200 caracteres")
            String comunidad,
            @Size(max = 200, message = "El aliado comunitario admite hasta 200 caracteres")
            String aliadoComunitario,
            @Min(value = 0, message = "Los beneficiarios no pueden ser negativos")
            @Max(value = 5000000, message = "El número de beneficiarios es demasiado alto")
            Integer beneficiarios,
            @Size(max = 20, message = "El periodo académico admite hasta 20 caracteres")
            String periodoAcademico,
            @Size(max = 2000, message = "Los coautores admiten hasta 2000 caracteres")
            String coautores) {

        public List<UbicacionDeProyecto> comoUbicaciones() {
            return ubicaciones == null
                    ? null
                    : ubicaciones.stream().map(UbicacionEnviada::comoUbicacion).toList();
        }

        public FichaProyecto comoFicha() {
            return new FichaProyecto(
                    limpiar(titulo), categoriaId, tipoId, municipioId,
                    limpiar(resumen), limpiar(planteamientoProblema), limpiar(justificacion),
                    limpiar(objetivoGeneral), sinVacios(objetivosEspecificos), limpiar(metodologia),
                    limpiar(impacto), sinVacios(palabrasClave),
                    ano == null ? null : ano.shortValue(),
                    limpiar(comunidad), limpiar(aliadoComunitario), beneficiarios,
                    limpiar(periodoAcademico), limpiar(coautores));
        }

        private static String limpiar(String valor) {
            return valor == null || valor.isBlank() ? null : valor.strip();
        }

        private static List<String> sinVacios(List<String> valores) {
            return valores == null
                    ? List.of()
                    : valores.stream().filter(v -> v != null && !v.isBlank()).map(String::strip).toList();
        }
    }
}
