package com.ideario.banco.territorial.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.ideario.banco.territorial.config.MapaTerritorialProperties;
import com.ideario.banco.territorial.domain.AgrupacionOds;
import com.ideario.banco.territorial.domain.RepresentacionTerritorial;
import com.ideario.banco.territorial.repository.ProyeccionTerritorial;
import java.time.Instant;
import java.util.List;

/** Contratos de lectura deliberadamente independientes de los DTO administrativos. */
public final class RespuestasTerritoriales {

    private RespuestasTerritoriales() {
    }

    public record Pagina(int number, int size, long totalElements, int totalPages) {
        public static Pagina de(int number, int size, long totalElements) {
            int pages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
            return new Pagina(number, size, totalElements, pages);
        }
    }

    public record Listado<T>(List<T> content, Pagina page) {
    }

    public record LimitesIniciales(double oeste, double sur, double este, double norte) {
    }

    public record Configuracion(
            String styleUrl,
            String attribution,
            LimitesIniciales limitesIniciales) {

        private static final LimitesIniciales CARIBE_COLOMBIANO =
                new LimitesIniciales(-76.5, 7.4, -71.0, 12.6);

        public static Configuracion de(MapaTerritorialProperties propiedades) {
            return new Configuracion(
                    propiedades.styleUrl().toString(),
                    "OpenFreeMap · OpenStreetMap · DANE",
                    CARIBE_COLOMBIANO);
        }
    }

    public record Medicion(
            String tipo,
            String unidad,
            boolean ajustadoPorPoblacion,
            boolean ajustadoPorUniversidades,
            boolean calorDisponible,
            String razonNoDisponible,
            int minimoTotalUbicable,
            int minimoMunicipios,
            int minimoPorMunicipioParaCalor,
            List<Tramo> tramos) {
    }

    public record Tramo(int desde, Integer hasta, RepresentacionTerritorial representacion) {
    }

    /**
     * @param ubicables   cuántos proyectos se pueden situar
     * @param ubicaciones en cuántos sitios están, contando una vez por
     *                    municipio. Es lo que suman las chinchetas del mapa, y
     *                    por eso viaja: sin este número, contar las gotas nunca
     *                    daba {@code ubicables} y parecía que el mapa se
     *                    inventaba proyectos al hacer zoom
     */
    public record CoberturaMapa(
            long proyectosVisibles,
            long ubicables,
            long ubicaciones,
            long sinMunicipio,
            long municipiosConDatos) {
    }

    public record MunicipioRef(String id, String nombre, String codigoDane) {
    }

    public record DepartamentoRef(String id, String nombre, String codigoDane) {
    }

    public record MunicipioAgregado(
            MunicipioRef municipio,
            DepartamentoRef departamento,
            double latitud,
            double longitud,
            long proyectos,
            long pesoCalor,
            RepresentacionTerritorial representacion) {
    }

    /**
     * Un hexágono con su recuento y su polígono ya resuelto.
     *
     * <p>Los vértices viajan calculados desde aquí y no como índice a descifrar
     * en el navegador: la trigonometría vive en un solo sitio, con pruebas, y el
     * cliente se limita a pintar lo que recibe.
     */
    public record Hexagono(String indice, long proyectos, double[][] vertices) {
    }

    /**
     * Centro de una celda usada para agrupar marcadores, no para representar
     * calor. La posición se calcula en el servidor desde el mismo índice que
     * produjo el recuento, de modo que todos los clientes dibujan la gota en
     * el centro geométrico exacto.
     */
    public record CeldaAgregada(
            String indice, long proyectos, double latitud, double longitud) {
    }

    /**
     * Marcadores agregados para el nivel de zoom solicitado.
     *
     * <p>A diferencia de {@link Hexagonos}, esta respuesta no depende del
     * mínimo estadístico del calor: una sola ubicación también tiene que
     * persistir y aparecer centrada.
     */
    public record Agregados(
            int resolucion, double ladoEnKilometros, List<CeldaAgregada> content) {
    }

    /**
     * Recuento por departamento. Lleva el código DANE porque es la clave con la
     * que el cliente lo une a la geometría, que se sirve como archivo estático:
     * los polígonos no cambian nunca y pesan, los recuentos cambian a cada
     * decisión y no pesan nada.
     */
    public record Departamento(
            String id, String nombre, String codigoDane, long proyectos) {
    }

    public record Departamentos(List<Departamento> content) {
    }

    /**
     * Un territorio con su contorno.
     *
     * <p>{@code poligonos} viaja como {@link JsonNode} y no como una maraña de
     * {@code double[][][][]}: son las coordenadas tal cual salieron del GeoJSON
     * del DANE y lo único que se hace con ellas es reenviarlas. Convertirlas a
     * arreglos de Java para volver a serializarlas idénticas solo añadiría un
     * sitio donde equivocarse con el orden [longitud, latitud].
     */
    public record Region(String id, String nombre, String codigoDane, JsonNode poligonos) {
    }

    /**
     * El territorio del que trata la plataforma.
     *
     * <p>El país sirve de recorte para el velo gris —lo que queda fuera no es
     * que se haya perdido, es que no compete— y los ocho departamentos son el
     * Caribe. No lleva filtros: el territorio no cambia con lo que se consulte.
     */
    public record Limites(Region pais, List<Region> departamentos) {
    }

    /**
     * La capa de calor completa.
     *
     * <p>{@code disponible} en falso con {@code motivo} explicado es una
     * respuesta legítima, no un error: con pocas observaciones el mapa se niega
     * a dibujar una densidad que no existe, y decir por qué evita que parezca
     * que falló la carga.
     *
     * <p>{@code ladoEnKilometros} viaja para que la leyenda pueda decir de qué
     * tamaño es cada celda. Una mancha sin escala no se puede interpretar.
     */
    public record Hexagonos(
            int resolucion,
            double ladoEnKilometros,
            boolean disponible,
            String motivo,
            List<Hexagono> content) {
    }

    public record Municipios(
            Medicion medicion,
            CoberturaMapa cobertura,
            List<MunicipioAgregado> content,
            Pagina page) {
    }

    public record Categoria(String id, String nombre, String slug) {
        static Categoria de(ProyeccionTerritorial.Categoria categoria) {
            return categoria == null ? null
                    : new Categoria(
                            identificador(categoria.id()), categoria.nombre(), categoria.slug());
        }
    }

    public record MunicipioMarcador(String id, String nombre, double latitud, double longitud) {
        static MunicipioMarcador de(ProyeccionTerritorial.Municipio municipio) {
            return new MunicipioMarcador(
                    identificador(municipio.id()), municipio.nombre(),
                    municipio.latitud(), municipio.longitud());
        }
    }

    public record ProyectoMinimo(
            String id,
            String codigo,
            String titulo,
            String estado,
            String autorId,
            String tutorId,
            Categoria categoria,
            MunicipioMarcador municipio,
            String departamento,
            String resumen,
            String autor,
            String tipo,
            Short ano,
            DocumentoPrincipal documento,
            List<OdsEnFila> ods) {

        public static ProyectoMinimo de(ProyeccionTerritorial.ProyectoMinimo proyecto) {
            return new ProyectoMinimo(
                    identificador(proyecto.id()), proyecto.codigo(), proyecto.titulo(),
                    proyecto.estado(),
                    identificador(proyecto.autorId()), identificador(proyecto.tutorId()),
                    Categoria.de(proyecto.categoria()), MunicipioMarcador.de(proyecto.municipio()),
                    proyecto.departamento(), proyecto.resumen(), proyecto.autor(), proyecto.tipo(),
                    proyecto.ano(),
                    DocumentoPrincipal.de(proyecto.documento()),
                    proyecto.ods().stream().map(OdsEnFila::de).toList());
        }
    }

    /** La portada de una fila: solo lo que hace falta para dibujarla. */
    public record DocumentoPrincipal(String id, String nombre, long tamano) {
        static DocumentoPrincipal de(ProyeccionTerritorial.Adjunto adjunto) {
            return adjunto == null ? null : new DocumentoPrincipal(
                    identificador(adjunto.id()), adjunto.nombre(), adjunto.tamano());
        }
    }

    /** La contribución validada tal y como la pinta una fila de resultados. */
    public record OdsEnFila(short numero, String nombre, String color) {
        static OdsEnFila de(ProyeccionTerritorial.OdsEnFila ods) {
            return new OdsEnFila(ods.numero(), ods.nombre(), ods.color());
        }
    }

    public record Opcion(String id, String nombre) {
        public static Opcion de(ProyeccionTerritorial.Opcion opcion) {
            return new Opcion(opcion.id(), opcion.nombre());
        }
    }

    public record Fechas(Instant creadoEl, Instant recibidoEl, Instant publicadoEl) {
    }

    public record MunicipioDetalle(String id, String nombre) {
    }

    public record DepartamentoDetalle(String id, String nombre) {
    }

    public record Ubicacion(
            MunicipioDetalle municipio,
            DepartamentoDetalle departamento,
            double latitud,
            double longitud) {
    }

    public record AdjuntoPublico(String id, String nombre, long tamano, String contenidoUrl) {
        static AdjuntoPublico de(ProyeccionTerritorial.Adjunto adjunto) {
            return new AdjuntoPublico(
                    identificador(adjunto.id()), adjunto.nombre(), adjunto.tamano(),
                    "/api/v1/publico/adjuntos/" + adjunto.id() + "/contenido");
        }
    }

    public record OdsDetalle(
            short numero,
            String nombre,
            String color,
            boolean principal,
            String contribucion,
            boolean origenAutomatico) {
        static OdsDetalle de(ProyeccionTerritorial.ContribucionOds ods) {
            return new OdsDetalle(
                    ods.numero(), ods.nombre(), ods.color(), ods.principal(),
                    ods.contribucion(), ods.origenAutomatico());
        }
    }

    public record ProyectoDetalle(
            String id,
            String codigo,
            String titulo,
            String estado,
            String autorId,
            String tutorId,
            String autor,
            String grupo,
            Categoria categoria,
            String tipo,
            Fechas fechas,
            String resumen,
            String objetivoGeneral,
            List<String> objetivosEspecificos,
            String impactoNarrativo,
            Ubicacion ubicacion,
            List<AdjuntoPublico> adjuntosPublicos,
            List<OdsDetalle> ods) {

        public static ProyectoDetalle de(ProyeccionTerritorial.Ficha ficha) {
            ProyeccionTerritorial.Ubicacion lugar = ficha.ubicacion();
            Ubicacion ubicacion = lugar == null ? null : new Ubicacion(
                    new MunicipioDetalle(
                            identificador(lugar.municipioId()), lugar.municipio()),
                    new DepartamentoDetalle(
                            identificador(lugar.departamentoId()), lugar.departamento()),
                    lugar.latitud(), lugar.longitud());
            return new ProyectoDetalle(
                    identificador(ficha.id()), ficha.codigo(), ficha.titulo(), ficha.estado(),
                    identificador(ficha.autorId()), identificador(ficha.tutorId()),
                    ficha.autor(),
                    ficha.grupo(), Categoria.de(ficha.categoria()), ficha.tipo(),
                    new Fechas(ficha.creadoEl(), ficha.recibidoEl(), ficha.publicadoEl()),
                    ficha.resumen(), ficha.objetivoGeneral(), ficha.objetivosEspecificos(),
                    ficha.impactoNarrativo(), ubicacion,
                    ficha.adjuntosPublicos().stream().map(AdjuntoPublico::de).toList(),
                    ficha.ods().stream().map(OdsDetalle::de).toList());
        }
    }

    public record CriterioIndicador(String medida, String nota) {
    }

    public record CoberturaOds(
            long proyectosVisibles,
            long sinDeclaracion,
            long declaradoSinValidar,
            long validado) {
    }

    public record GrupoIndicador(
            String tipo, String id, String nombre, Double latitud, Double longitud) {
    }

    public record OdsIndicador(
            short numero,
            String nombre,
            String color,
            long proyectos,
            long principales,
            long secundarios,
            long originadosEnSugerenciaAutomatica) {
    }

    public record Indicador(
            GrupoIndicador grupo,
            long proyectosUnicos,
            List<OdsIndicador> ods) {
    }

    public record Indicadores(
            CriterioIndicador criterio,
            CoberturaOds cobertura,
            List<Indicador> content,
            Pagina page) {
    }

    public static GrupoIndicador grupo(
            AgrupacionOds agrupacion, String id, String nombre, Double latitud, Double longitud) {
        return new GrupoIndicador(agrupacion.valor(), id, nombre, latitud, longitud);
    }

    private static String identificador(Long valor) {
        return valor == null ? null : valor.toString();
    }
}
