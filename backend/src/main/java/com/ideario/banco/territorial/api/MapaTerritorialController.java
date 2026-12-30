package com.ideario.banco.territorial.api;

import com.ideario.banco.territorial.domain.EstadoTerritorial;
import com.ideario.banco.territorial.domain.TipoFiltroTerritorial;
import com.ideario.banco.territorial.repository.FiltroTerritorial;
import com.ideario.banco.territorial.service.MapaTerritorialService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "Mapa territorial")
@RestController
@RequestMapping("/api/v1/mapa")
public class MapaTerritorialController {

    private static final int MAXIMO_AGREGADOS = 250;
    private static final int MAXIMO_PROYECTOS = 500;
    private static final int MAXIMO_FILTROS = 100;

    private final MapaTerritorialService servicio;

    public MapaTerritorialController(MapaTerritorialService servicio) {
        this.servicio = servicio;
    }

    @Operation(summary = "Proveedor intercambiable de estilo y terreno. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/configuracion")
    public RespuestasTerritoriales.Configuracion configuracion() {
        return servicio.configuracion();
    }

    /**
     * El zoom llega como parámetro pero <strong>la resolución la decide el
     * servidor</strong>. Si el cliente pudiera pedir el nivel más fino sobre
     * todo el Caribe, tendría en la mano la consulta más cara del sistema.
     */
    @Operation(summary = "Mapa de calor hexagonal para el área visible. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/calor")
    public RespuestasTerritoriales.Hexagonos calor(
            @RequestParam(defaultValue = "6") double zoom,
            @RequestParam(required = false) @Positive Long categoriaId,
            @RequestParam(required = false) EstadoTerritorial estado,
            @RequestParam(required = false) @Positive Long grupoId,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) @Positive Long departamentoId,
            @RequestParam(required = false) @Positive Long municipioId) {
        return servicio.hexagonos(
                new FiltroTerritorial(
                        categoriaId, estado, grupoId, ano, departamentoId, municipioId), zoom);
    }

    /**
     * El mismo recuento espacial del calor, expuesto como marcadores
     * persistentes y sin umbral estadístico. Al acercarse, el servidor elige
     * una rejilla más fina y una gota grande se reparte en varias pequeñas.
     */
    @Operation(summary = "Marcadores hexagonales progresivos para el mapa. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/agregados")
    public RespuestasTerritoriales.Agregados agregados(
            @RequestParam(defaultValue = "6.5") double zoom,
            @RequestParam(required = false) @Positive Long categoriaId,
            @RequestParam(required = false) EstadoTerritorial estado,
            @RequestParam(required = false) @Positive Long grupoId,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) @Positive Long departamentoId,
            @RequestParam(required = false) @Positive Long municipioId) {
        return servicio.agregados(
                new FiltroTerritorial(
                        categoriaId, estado, grupoId, ano, departamentoId, municipioId), zoom);
    }

    /**
     * El territorio, aparte de los recuentos.
     *
     * <p>Van en respuestas distintas porque cambian a ritmos distintos: los
     * polígonos no cambian nunca y pesan trescientos kilobytes; los recuentos
     * cambian con cada decisión y no pesan nada. Juntarlos reenviaría el
     * territorio entero cada vez que alguien toca un filtro.
     *
     * <p>Por eso lleva ETag y caducidad de un día: la segunda visita no se
     * baja nada, y si el archivo se regenera la huella cambia y el navegador
     * se entera. Se unen por código DANE.
     */
    @Operation(summary = "Contorno del país y de los departamentos del Caribe. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/limites")
    public ResponseEntity<RespuestasTerritoriales.Limites> limites(
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false)
            String versionEnElCliente) {

        var respuesta = servicio.limites();
        String etiqueta = "\"" + respuesta.version() + "\"";

        if (etiqueta.equals(versionEnElCliente)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etiqueta).build();
        }

        return ResponseEntity.ok()
                .eTag(etiqueta)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .body(respuesta.limites());
    }

    /**
     * Solo los recuentos. La geometría va aparte, en {@code /limites}, y el
     * cliente une las dos por código DANE.
     */
    @Operation(summary = "Recuento de proyectos por departamento. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/departamentos")
    public RespuestasTerritoriales.Departamentos departamentos(
            @RequestParam(required = false) @Positive Long categoriaId,
            @RequestParam(required = false) EstadoTerritorial estado,
            @RequestParam(required = false) @Positive Long grupoId,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) @Positive Long departamentoId,
            @RequestParam(required = false) @Positive Long municipioId) {
        return servicio.departamentos(
                new FiltroTerritorial(
                        categoriaId, estado, grupoId, ano, departamentoId, municipioId));
    }

    @Operation(summary = "Conteo territorial y representación honesta del calor. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/municipios")
    public RespuestasTerritoriales.Municipios municipios(
            @RequestParam(required = false) @Positive Long categoriaId,
            @RequestParam(required = false) EstadoTerritorial estado,
            @RequestParam(required = false) @Positive Long grupoId,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) @Positive Long departamentoId,
            @RequestParam(required = false) @Positive Long municipioId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "250") int size) {
        return servicio.municipios(
                new FiltroTerritorial(
                        categoriaId, estado, grupoId, ano, departamentoId, municipioId),
                pagina(page), tamano(size, MAXIMO_AGREGADOS));
    }

    /**
     * El recorte territorial se hace aquí y no en el navegador.
     *
     * <p>El mapa pide los proyectos de un solo departamento cuando el usuario
     * entra en él. Filtrar en el cliente sobre una descarga general obligaría a
     * bajar la primera página del territorio entero y dejaría fuera, en
     * silencio, todo lo que no cupiera en ella: el recuento saldría corto y
     * nadie podría notarlo.
     */
    @Operation(summary = "Proyectos mínimos para marcadores del mapa. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/proyectos")
    public RespuestasTerritoriales.Listado<RespuestasTerritoriales.ProyectoMinimo> proyectos(
            @RequestParam(required = false) @Positive Long categoriaId,
            @RequestParam(required = false) EstadoTerritorial estado,
            @RequestParam(required = false) @Positive Long grupoId,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) @Positive Long departamentoId,
            @RequestParam(required = false) @Positive Long municipioId,
            /*
             * Recorta a los proyectos con contribución VALIDADA a ese objetivo.
             * Fuera de 1..17 responde 400 y no se ignora: ignorarlo devolvería
             * la lista entera como si el recorte se hubiera aplicado, y quien
             * abrió «los 3 proyectos del ODS 4» vería trece sin enterarse.
             */
            @RequestParam(required = false) @Min(1) @Max(17) Short numeroOds,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return servicio.proyectos(
                new FiltroTerritorial(
                        categoriaId, estado, grupoId, ano, departamentoId, municipioId),
                numeroOds, pagina(page), tamano(size, MAXIMO_PROYECTOS));
    }

    @Operation(summary = "Ficha territorial de un proyecto visible. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/proyectos/{codigo}")
    public RespuestasTerritoriales.ProyectoDetalle proyecto(
            @PathVariable @NotBlank @Size(max = 64) String codigo) {
        return servicio.porCodigo(codigo);
    }

    @Operation(summary = "Opciones presentes en el alcance visible. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/filtros")
    public RespuestasTerritoriales.Listado<RespuestasTerritoriales.Opcion> filtros(
            @RequestParam TipoFiltroTerritorial tipo,
            @RequestParam(required = false) @Size(max = 100) String texto,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return servicio.filtros(
                tipo, texto, pagina(page), tamano(size, MAXIMO_FILTROS));
    }

    private static int pagina(int solicitada) {
        return Math.max(solicitada, 0);
    }

    private static int tamano(int solicitado, int maximo) {
        return Math.clamp(solicitado, 1, maximo);
    }
}
