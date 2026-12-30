package com.ideario.banco.territorial.service;

import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.territorial.api.RespuestasTerritoriales;
import com.ideario.banco.territorial.config.GeometriaDelCaribe;
import com.ideario.banco.territorial.config.MapaTerritorialProperties;
import com.ideario.banco.territorial.domain.RepresentacionTerritorial;
import com.ideario.banco.territorial.domain.RejillaHexagonal;
import com.ideario.banco.territorial.domain.ResolucionHexagonal;
import com.ideario.banco.territorial.domain.TipoFiltroTerritorial;
import com.ideario.banco.territorial.repository.FiltroTerritorial;
import com.ideario.banco.territorial.repository.MapaTerritorialRepository;
import com.ideario.banco.territorial.repository.ProyeccionTerritorial;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MapaTerritorialService {

    /**
     * Tope de hexágonos por respuesta. No es paginación: una mancha partida en
     * páginas no es una mancha. Es el corte que impide que un alejamiento
     * extremo pida la rejilla entera, y va sobrado —el Caribe en la resolución
     * más fina no llega a esta cifra— porque los hexágonos vienen ordenados de
     * más a menos proyectos: si alguna vez se recorta, se pierde la cola, que es
     * justo lo que menos pinta.
     */
    private static final int MAXIMO_HEXAGONOS = 2000;

    private static final Logger LOGGER = LoggerFactory.getLogger(MapaTerritorialService.class);

    /** Identificador del país en la respuesta; no es un código DANE. */
    private static final String ID_DEL_PAIS = "co";

    private final MapaTerritorialRepository repositorio;
    private final AlcanceTerritorialService alcanceService;
    private final MapaTerritorialProperties propiedades;
    private final GeometriaDelCaribe geometria;

    public MapaTerritorialService(
            MapaTerritorialRepository repositorio,
            AlcanceTerritorialService alcanceService,
            MapaTerritorialProperties propiedades,
            GeometriaDelCaribe geometria) {
        this.repositorio = repositorio;
        this.alcanceService = alcanceService;
        this.propiedades = propiedades;
        this.geometria = geometria;
    }

    /**
     * Contorno del país y de los departamentos del Caribe.
     *
     * <p>La geometría sale del archivo del DANE y los identificadores y
     * nombres salen de la tabla {@code departments}: se unen por código DANE,
     * que es la única clave estable entre las dos: el nombre no sirve —el
     * archivo dice «ARCHIPIÉLAGO DE SAN ANDRÉS, PROVIDENCIA Y SANTA CATALINA»
     * y la tabla lo escribe de otra forma— y el identificador de la tabla no
     * existe en el archivo.
     *
     * <p>Un departamento del catálogo <strong>sin geometría se omite y se
     * registra como error</strong>. Omitirlo callando dejaría un hueco en el
     * mapa que nadie sabría explicar; reventar dejaría toda la API caída por
     * una capa de dibujo.
     */
    @Transactional(readOnly = true)
    public LimitesConVersion limites() {
        var catalogo = repositorio.catalogoDeDepartamentos();
        var regiones = new java.util.ArrayList<RespuestasTerritoriales.Region>(catalogo.size());

        for (var departamento : catalogo) {
            var poligonos = geometria.porCodigoDane(departamento.codigoDane());
            if (poligonos.isEmpty()) {
                LOGGER.error(
                        "El departamento {} ({}) está en el catálogo pero no tiene geometría"
                                + " en el archivo del DANE: no se dibujará en el mapa",
                        departamento.nombre(), departamento.codigoDane());
                continue;
            }
            regiones.add(new RespuestasTerritoriales.Region(
                    String.valueOf(departamento.id()),
                    departamento.nombre(),
                    departamento.codigoDane(),
                    poligonos.get()));
        }

        var pais = new RespuestasTerritoriales.Region(
                ID_DEL_PAIS, "Colombia", null, geometria.pais());

        return new LimitesConVersion(
                new RespuestasTerritoriales.Limites(pais, List.copyOf(regiones)),
                version(catalogo));
    }

    /**
     * Versión de la representación, para que el cliente revalide en vez de
     * volver a bajarse trescientos kilobytes que no han cambiado.
     *
     * <p>Mezcla la huella del archivo con la firma del catálogo: cambia si se
     * regenera la geometría y también si a un departamento le cambian el
     * nombre o el identificador, que es todo lo que puede variar en la
     * respuesta.
     */
    private String version(List<ProyeccionTerritorial.DepartamentoDelCatalogo> catalogo) {
        var firma = new StringBuilder(geometria.huella());
        for (var departamento : catalogo) {
            firma.append('|').append(departamento.id())
                    .append(':').append(departamento.codigoDane())
                    .append(':').append(departamento.nombre());
        }
        return geometria.huella() + '-'
                + Integer.toHexString(firma.toString().hashCode());
    }

    /** Los límites junto a la versión de esa representación. */
    public record LimitesConVersion(RespuestasTerritoriales.Limites limites, String version) {
    }

    public RespuestasTerritoriales.Configuracion configuracion() {
        return RespuestasTerritoriales.Configuracion.de(propiedades);
    }

    @Transactional(readOnly = true)
    /**
     * Mapa de calor hexagonal.
     *
     * <p>La resolución la decide el zoom aquí, no el cliente: pedirla como
     * parámetro dejaría que cualquiera solicitara el nivel más fino sobre todo
     * el Caribe, que es la consulta más cara del sistema.
     *
     * <p>Si la cobertura no llega al mínimo, <strong>se devuelve la lista vacía
     * y se dice por qué</strong>. Es la misma regla de honestidad que ya rige el
     * calor por municipio: con pocas observaciones una mancha sugiere una
     * densidad que no existe, y callarse el motivo haría pensar que falló la
     * carga.
     */
    public RespuestasTerritoriales.Hexagonos hexagonos(FiltroTerritorial filtro, double zoom) {
        var alcance = alcanceService.actual();
        ProyeccionTerritorial.Cobertura cobertura = repositorio.cobertura(alcance, filtro);
        var resolucion = com.ideario.banco.territorial.domain.ResolucionHexagonal.paraZoom(zoom);

        if (!calorDisponible(cobertura)) {
            return new RespuestasTerritoriales.Hexagonos(
                    resolucion.nivel(),
                    resolucion.ladoEnKilometros(),
                    false,
                    "Volumen insuficiente para una representación continua",
                    List.of());
        }

        var filas = repositorio.hexagonos(alcance, filtro, resolucion, MAXIMO_HEXAGONOS).stream()
                .map(fila -> new RespuestasTerritoriales.Hexagono(
                        fila.indice(),
                        fila.proyectos(),
                        com.ideario.banco.territorial.domain.RejillaHexagonal.vertices(fila.indice())))
                .toList();

        return new RespuestasTerritoriales.Hexagonos(
                resolucion.nivel(), resolucion.ladoEnKilometros(), true, null, filas);
    }

    /**
     * Gotas agregadas por una rejilla que se subdivide con el zoom.
     *
     * <p>Comparte la consulta y la autoridad de resolución con el calor, pero
     * no su umbral estadístico: estos conteos son marcadores discretos y deben
     * existir incluso cuando solo hay un proyecto visible tras filtrar.
     */
    @Transactional(readOnly = true)
    public RespuestasTerritoriales.Agregados agregados(FiltroTerritorial filtro, double zoom) {
        var alcance = alcanceService.actual();
        ResolucionHexagonal resolucion = ResolucionHexagonal.paraZoom(zoom);
        var celdas = repositorio.hexagonos(
                        alcance, filtro, resolucion, MAXIMO_HEXAGONOS)
                .stream()
                .map(fila -> new RespuestasTerritoriales.CeldaAgregada(
                        fila.indice(), fila.proyectos(), fila.latitudRepresentativa(),
                        fila.longitudRepresentativa()))
                .toList();
        return new RespuestasTerritoriales.Agregados(
                resolucion.nivel(), resolucion.ladoEnKilometros(), celdas);
    }

    /**
     * Recuentos por departamento para la capa departamental.
     *
     * <p>Solo los números. La geometría se sirve como archivo estático y el
     * cliente los une por código DANE: los polígonos no cambian nunca y pesan,
     * los recuentos cambian con cada decisión y no pesan. Devolverlos juntos
     * reenviaría cientos de kilobytes idénticos en cada filtro que el usuario
     * toque.
     */
    @Transactional(readOnly = true)
    public RespuestasTerritoriales.Departamentos departamentos(FiltroTerritorial filtro) {
        var filas = repositorio.departamentos(alcanceService.actual(), filtro).stream()
                .map(fila -> new RespuestasTerritoriales.Departamento(
                        String.valueOf(fila.departamentoId()),
                        fila.departamento(),
                        fila.codigoDane(),
                        fila.proyectos()))
                .toList();

        return new RespuestasTerritoriales.Departamentos(filas);
    }

    public RespuestasTerritoriales.Municipios municipios(
            FiltroTerritorial filtro, int pagina, int tamano) {
        var alcance = alcanceService.actual();
        ProyeccionTerritorial.Cobertura cobertura = repositorio.cobertura(alcance, filtro);
        boolean calorDisponible = calorDisponible(cobertura);
        List<RespuestasTerritoriales.MunicipioAgregado> filas = repositorio.municipios(
                        alcance, filtro, tamano, (long) pagina * tamano)
                .stream()
                .map(fila -> municipio(fila, calorDisponible))
                .toList();

        return new RespuestasTerritoriales.Municipios(
                medicion(cobertura, calorDisponible),
                new RespuestasTerritoriales.CoberturaMapa(
                        cobertura.proyectosVisibles(), cobertura.ubicables(),
                        cobertura.ubicaciones(),
                        cobertura.sinMunicipio(), cobertura.municipiosConDatos()),
                filas,
                RespuestasTerritoriales.Pagina.de(
                        pagina, tamano, cobertura.municipiosConDatos()));
    }

    /**
     * Los proyectos de un recorte territorial, opcionalmente los de un solo ODS.
     *
     * <p>{@code numeroOds} nulo es «todos», no «ninguno»: es lo que pide la
     * lista del departamento, que no habla de objetivos. Con número, responde a
     * la pregunta que abre la ficha de un ODS —cuáles son esos tres proyectos—
     * y lo hace contra la contribución validada, la misma que ya contó la ficha.
     */
    @Transactional(readOnly = true)
    public RespuestasTerritoriales.Listado<RespuestasTerritoriales.ProyectoMinimo> proyectos(
            FiltroTerritorial filtro, Short numeroOds, int pagina, int tamano) {
        var alcance = alcanceService.actual();
        long total = repositorio.totalProyectos(alcance, filtro, numeroOds);
        var filas = repositorio.proyectos(
                alcance, filtro, numeroOds, tamano, (long) pagina * tamano);
        // La lista del mapa es la del repositorio público vista desde el
        // territorio: tiene que enseñar lo mismo de cada proyecto, y los ODS
        // salen de la misma vista de contribución validada.
        var odsPorProyecto = repositorio.odsPorProyecto(
                filas.stream().map(ProyeccionTerritorial.ProyectoMinimo::id).toList());
        var content = filas.stream()
                .map(fila -> fila.conOds(odsPorProyecto.getOrDefault(fila.id(), List.of())))
                .map(RespuestasTerritoriales.ProyectoMinimo::de)
                .toList();
        return new RespuestasTerritoriales.Listado<>(
                content, RespuestasTerritoriales.Pagina.de(pagina, tamano, total));
    }

    @Transactional(readOnly = true)
    public RespuestasTerritoriales.ProyectoDetalle porCodigo(String codigo) {
        var alcance = alcanceService.actual();
        return repositorio.porCodigo(codigo, alcance)
                .map(RespuestasTerritoriales.ProyectoDetalle::de)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));
    }

    @Transactional(readOnly = true)
    public RespuestasTerritoriales.Listado<RespuestasTerritoriales.Opcion> filtros(
            TipoFiltroTerritorial tipo, String texto, int pagina, int tamano) {
        var alcance = alcanceService.actual();
        long total = repositorio.totalOpciones(tipo, texto, alcance);
        var content = repositorio.opciones(
                        tipo, texto, alcance, tamano, (long) pagina * tamano)
                .stream().map(RespuestasTerritoriales.Opcion::de).toList();
        return new RespuestasTerritoriales.Listado<>(
                content, RespuestasTerritoriales.Pagina.de(pagina, tamano, total));
    }

    private boolean calorDisponible(ProyeccionTerritorial.Cobertura cobertura) {
        return cobertura.ubicables() >= propiedades.heatMinimumTotalProjects()
                && cobertura.municipiosConDatos() >= propiedades.heatMinimumMunicipalities()
                && cobertura.maximoPorMunicipio() >= propiedades.heatMinimumWeight();
    }

    private RespuestasTerritoriales.Medicion medicion(
            ProyeccionTerritorial.Cobertura cobertura, boolean calorDisponible) {
        return new RespuestasTerritoriales.Medicion(
                "conteo_absoluto",
                "proyectos visibles por municipio",
                false,
                false,
                calorDisponible,
                calorDisponible ? null : razonSinCalor(cobertura),
                propiedades.heatMinimumTotalProjects(),
                propiedades.heatMinimumMunicipalities(),
                propiedades.heatMinimumWeight(),
                List.of(
                        new RespuestasTerritoriales.Tramo(
                                0, propiedades.heatLowThreshold() - 1,
                                RepresentacionTerritorial.CONTEO_PUNTUAL),
                        new RespuestasTerritoriales.Tramo(
                                propiedades.heatLowThreshold(),
                                propiedades.heatMediumThreshold() - 1,
                                RepresentacionTerritorial.CALOR_BAJO),
                        new RespuestasTerritoriales.Tramo(
                                propiedades.heatMediumThreshold(),
                                propiedades.heatHighThreshold() - 1,
                                RepresentacionTerritorial.CALOR_MEDIO),
                        new RespuestasTerritoriales.Tramo(
                                propiedades.heatHighThreshold(), null,
                                RepresentacionTerritorial.CALOR_ALTO)));
    }

    private String razonSinCalor(ProyeccionTerritorial.Cobertura cobertura) {
        if (cobertura.ubicables() < propiedades.heatMinimumTotalProjects()) {
            return "Se requieren al menos " + propiedades.heatMinimumTotalProjects()
                    + " proyectos visibles con municipio para mostrar densidad.";
        }
        if (cobertura.municipiosConDatos() < propiedades.heatMinimumMunicipalities()) {
            return "Se requieren proyectos en al menos "
                    + propiedades.heatMinimumMunicipalities()
                    + " municipios para mostrar densidad territorial.";
        }
        return "Ningún municipio alcanza el mínimo de "
                + propiedades.heatMinimumWeight()
                + " proyectos para representarse como calor.";
    }

    private RespuestasTerritoriales.MunicipioAgregado municipio(
            ProyeccionTerritorial.MunicipioAgregado fila, boolean calorDisponible) {
        RepresentacionTerritorial representacion = calorDisponible
                ? representacion(fila.proyectos())
                : RepresentacionTerritorial.CONTEO_PUNTUAL;
        long peso = fila.proyectos() < propiedades.heatMinimumWeight() ? 0L : fila.proyectos();
        return new RespuestasTerritoriales.MunicipioAgregado(
                new RespuestasTerritoriales.MunicipioRef(
                        fila.municipioId().toString(), fila.municipio(), fila.codigoDaneMunicipio()),
                new RespuestasTerritoriales.DepartamentoRef(
                        fila.departamentoId().toString(), fila.departamento(), fila.codigoDaneDepartamento()),
                fila.latitud(), fila.longitud(), fila.proyectos(), peso, representacion);
    }

    private RepresentacionTerritorial representacion(long proyectos) {
        if (proyectos < propiedades.heatLowThreshold()) {
            return RepresentacionTerritorial.CONTEO_PUNTUAL;
        }
        if (proyectos < propiedades.heatMediumThreshold()) {
            return RepresentacionTerritorial.CALOR_BAJO;
        }
        if (proyectos < propiedades.heatHighThreshold()) {
            return RepresentacionTerritorial.CALOR_MEDIO;
        }
        return RepresentacionTerritorial.CALOR_ALTO;
    }
}
