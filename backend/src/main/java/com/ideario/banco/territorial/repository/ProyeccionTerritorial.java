package com.ideario.banco.territorial.repository;

import java.time.Instant;
import java.util.List;

/** Vistas de lectura propias del mapa; ninguna entidad JPA cruza módulos. */
public final class ProyeccionTerritorial {

    private ProyeccionTerritorial() {
    }

    /**
     * @param ubicables   proyectos que se pueden situar; un proyecto cuenta una
     *                    vez aunque se aplique en varios municipios
     * @param ubicaciones presencias, es decir pares proyecto-municipio: **lo
     *                    que suman las chinchetas del mapa**. Es mayor o igual
     *                    que {@code ubicables}, y viaja aparte porque son dos
     *                    preguntas distintas: cuántos proyectos hay y en
     *                    cuántos sitios están
     */
    public record Cobertura(
            long proyectosVisibles,
            long ubicables,
            long ubicaciones,
            long municipiosConDatos,
            long maximoPorMunicipio) {
        public long sinMunicipio() {
            return proyectosVisibles - ubicables;
        }
    }

    public record MunicipioAgregado(
            Long municipioId,
            String municipio,
            String codigoDaneMunicipio,
            Long departamentoId,
            String departamento,
            String codigoDaneDepartamento,
            double latitud,
            double longitud,
            long proyectos) {
    }

    /**
     * Un hexágono de la rejilla con su recuento.
     *
     * <p>No lleva geometría: el polígono se deriva del índice con
     * {@code RejillaHexagonal.vertices}. Guardarlo o transportarlo repetiría en
     * cada fila un dato que ya está implícito en el índice, y dejaría dos
     * verdades que pueden discrepar.
     */
    public record HexagonoAgregado(
            String indice,
            long proyectos,
            double latitudRepresentativa,
            double longitudRepresentativa) {
    }

    /** Un departamento con su recuento. La geometría viaja aparte. */
    public record DepartamentoAgregado(
            Long departamentoId, String departamento, String codigoDane, long proyectos) {
    }

    /**
     * Un departamento del catálogo, con o sin proyectos.
     *
     * <p>Es distinto de {@link DepartamentoAgregado}: aquel sale de los
     * proyectos visibles y por tanto <strong>omite los departamentos donde
     * todavía no hay ninguno</strong>, que es justo lo correcto para un
     * recuento y justo lo contrario de lo que necesita el mapa. El territorio
     * se dibuja aunque esté vacío.
     */
    public record DepartamentoDelCatalogo(Long id, String nombre, String codigoDane) {
    }

    public record Categoria(Long id, String nombre, String slug) {
    }

    public record Municipio(Long id, String nombre, double latitud, double longitud) {
    }

    public record ProyectoMinimo(
            Long id,
            String codigo,
            String titulo,
            String estado,
            Long autorId,
            Long tutorId,
            Categoria categoria,
            Municipio municipio,
            String departamento,
            String resumen,
            String autor,
            String tipo,
            Short ano,
            /**
             * El adjunto **público** más antiguo, que es el que la fila enseña
             * como portada. Nunca uno privado: la cara autenticada del mapa
             * lista proyectos sin publicar, y ahí no hay portada que enseñar.
             */
            Adjunto documento,
            /** Contribución ODS validada; se rellena aparte, no en la consulta. */
            List<OdsEnFila> ods) {

        public ProyectoMinimo conOds(List<OdsEnFila> objetivos) {
            return new ProyectoMinimo(id, codigo, titulo, estado, autorId, tutorId, categoria,
                    municipio, departamento, resumen, autor, tipo, ano, documento, objetivos);
        }
    }

    public record Opcion(String id, String nombre) {
    }

    public record Ficha(
            Long id,
            String codigo,
            String titulo,
            String estado,
            Long autorId,
            Long tutorId,
            String autor,
            String grupo,
            Categoria categoria,
            String tipo,
            Instant creadoEl,
            Instant recibidoEl,
            Instant publicadoEl,
            String resumen,
            String objetivoGeneral,
            List<String> objetivosEspecificos,
            String impactoNarrativo,
            Ubicacion ubicacion,
            List<Adjunto> adjuntosPublicos,
            List<ContribucionOds> ods) {
    }

    public record Ubicacion(
            Long municipioId,
            String municipio,
            Long departamentoId,
            String departamento,
            double latitud,
            double longitud) {
    }

    public record Adjunto(Long id, String nombre, long tamano) {
    }

    /**
     * La contribución tal y como la necesita una <em>fila</em> de resultados:
     * número, nombre y color, sin el texto de la contribución. Ese texto solo
     * se lee en la ficha, y arrastrarlo en un listado de cien filas serían cien
     * párrafos que nadie va a mirar.
     */
    public record OdsEnFila(short numero, String nombre, String color) {
    }

    public record ContribucionOds(
            short numero,
            String nombre,
            String color,
            boolean principal,
            String contribucion,
            boolean origenAutomatico) {
    }
}
