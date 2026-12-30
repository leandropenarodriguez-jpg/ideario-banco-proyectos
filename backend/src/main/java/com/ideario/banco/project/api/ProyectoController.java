package com.ideario.banco.project.api;

import com.ideario.banco.geo.service.TerritorioService;
import com.ideario.banco.project.api.SolicitudesDeProyecto.FichaEnviada;
import com.ideario.banco.project.api.SolicitudesDeProyecto.NuevoProyecto;
import com.ideario.banco.project.domain.PasoDeBorrador;
import com.ideario.banco.project.domain.ProjectEntity;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.project.domain.BandejaDelAutor;
import com.ideario.banco.project.repository.PublicationConsentRepository;
import com.ideario.banco.project.service.EdicionDeFicha;
import com.ideario.banco.project.service.FiltroDeCatalogo;
import com.ideario.banco.project.service.OrigenAcademico;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.SolicitudInvalidaException;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Proyectos: alta, ficha, consulta y envío (UC-02, UC-04).
 *
 * <p>El identificador del autor sale siempre del token ya verificado, nunca del
 * cuerpo ni de un parámetro: es la única forma de que un cliente no pueda
 * declararse dueño de un proyecto ajeno.
 *
 * <p><strong>Por qué ADMINISTRADOR aparece en los endpoints de autor.</strong>
 * El administrador de nivel superior es autor como cualquiera —decisión del
 * 28-jul— y su rol es ADMINISTRADOR, así que {@code @PreAuthorize} no puede
 * distinguirlo de uno corriente: la marca vive en la fila de la cuenta, no en el
 * token, y a propósito, porque un permiso que viaja en el token sobrevive a que
 * se le retire. La anotación deja pasar al rol y el servicio comprueba la marca
 * por identidad; a un administrador sin ella se le responde 403.
 */
@Tag(name = "Proyectos")
@RestController
@RequestMapping("/api/v1/proyectos")
public class ProyectoController {

    /** RNF §6.3: todo listado va paginado y con tope de tamaño. */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 100;

    private final ProyectoService proyectoService;
    private final PublicationConsentRepository consentimientoRepository;
    private final TerritorioService territorioService;

    public ProyectoController(
            ProyectoService proyectoService,
            PublicationConsentRepository consentimientoRepository,
            TerritorioService territorioService) {
        this.proyectoService = proyectoService;
        this.consentimientoRepository = consentimientoRepository;
        this.territorioService = territorioService;
    }

    @Operation(summary = "Crea un borrador anclado a un grupo académico. Autor autenticado.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @PostMapping
    public ResponseEntity<ProyectoResponse> crear(@Valid @RequestBody NuevoProyecto solicitud) {
        ProjectEntity proyecto = proyectoService.crearBorrador(
                UsuarioAutenticado.idActual(), solicitud.grupoId(), solicitud.tutorId());
        return ResponseEntity
                .created(URI.create("/api/v1/proyectos/" + proyecto.getId()))
                .body(detalleDe(proyecto));
    }

    @Operation(summary = "Bandeja propia con filtros. Autor autenticado.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @GetMapping("/mios")
    public PagedModel<ProyectoPropioResponse> mios(
            @RequestParam(defaultValue = "proyectos") String bandeja,
            @RequestParam(required = false) List<String> estado,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long entidadId,
            @RequestParam(required = false) Long facultadId,
            @RequestParam(required = false) Long asignaturaId,
            @RequestParam(required = false) Long grupoId,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) Instant cargadoDesde,
            @RequestParam(required = false) Long regionId,
            @RequestParam(required = false) Long departamentoId,
            @RequestParam(required = false) Long municipioId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        FiltroDeCatalogo recorte = new FiltroDeCatalogo(
                estadosDeFiltro(estado),
                categoriaId,
                new OrigenAcademico(entidadId, facultadId, asignaturaId, grupoId),
                texto,
                ano,
                cargadoDesde,
                territorioService.municipiosDelRecorte(regionId, departamentoId, municipioId));
        return new PagedModel<>(proyectoService
                .mios(
                        UsuarioAutenticado.idActual(),
                        bandejaDeFiltro(bandeja), recorte,
                        paginacion(page, size))
                .map(ProyectoPropioResponse::de));
    }

    @Operation(summary = "Cupo de borradores de la cuenta autora.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @GetMapping("/mios/cupo")
    public CupoDeBorradoresResponse cupoDeBorradores() {
        return CupoDeBorradoresResponse.de(
                proyectoService.cupoDeBorradores(UsuarioAutenticado.idActual()));
    }

    @Operation(summary = "Proyectos de estudiantes asignados al profesor tutor autenticado.")
    @PreAuthorize("hasRole('PROFESOR')")
    @GetMapping("/tutorados")
    public PagedModel<ProyectoDeCatalogoResponse> tutorados(
            @RequestParam(required = false) List<String> estado,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long entidadId,
            @RequestParam(required = false) Long facultadId,
            @RequestParam(required = false) Long asignaturaId,
            @RequestParam(required = false) Long grupoId,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) Instant cargadoDesde,
            @RequestParam(required = false) Long regionId,
            @RequestParam(required = false) Long departamentoId,
            @RequestParam(required = false) Long municipioId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        FiltroDeCatalogo recorte = new FiltroDeCatalogo(
                estadosDeFiltro(estado),
                categoriaId,
                new OrigenAcademico(entidadId, facultadId, asignaturaId, grupoId),
                texto,
                ano,
                cargadoDesde,
                territorioService.municipiosDelRecorte(regionId, departamentoId, municipioId));
        return new PagedModel<>(proyectoService
                .tutorados(UsuarioAutenticado.idActual(), recorte, paginacion(page, size))
                .map(ProyectoDeCatalogoResponse::de));
    }

    /**
     * <p>Los dos recortes jerárquicos llegan por partida cuádruple —región,
     * departamento y municipio por un lado; entidad, facultad, asignatura y grupo
     * por otro— y el cliente manda solo el nivel más fino que eligió. Mandarlos
     * todos obligaría al servidor a decidir cuál manda, y esa decisión ya la
     * tomó quien pulsó.
     */
    @Operation(summary = "Todos los proyectos con filtros. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping
    public PagedModel<ProyectoDeCatalogoResponse> todos(
            @RequestParam(required = false) List<String> estado,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long entidadId,
            @RequestParam(required = false) Long facultadId,
            @RequestParam(required = false) Long asignaturaId,
            @RequestParam(required = false) Long grupoId,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) Instant cargadoDesde,
            @RequestParam(required = false) Long regionId,
            @RequestParam(required = false) Long departamentoId,
            @RequestParam(required = false) Long municipioId,
            @RequestParam(required = false) Long tipoId,
            @RequestParam(required = false) Instant enviadoDesde,
            @RequestParam(required = false) Instant publicadoDesde,
            @RequestParam(required = false) List<Integer> ods,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        // La zona se traduce aquí y no en el servicio de proyectos: quien sabe de
        // qué región cuelga cada municipio es el módulo `geo`, y es su servicio la
        // puerta por la que se le pregunta. Traer sus repositorios a este módulo
        // ataría los dos por dentro.
        //
        // El origen académico NO se traduce: el proyecto guarda su grupo y la
        // cadena hasta la entidad se resuelve cruzando en la propia consulta del
        // catálogo, así que aquí viaja tal cual llegó.
        FiltroDeCatalogo recorte = new FiltroDeCatalogo(
                estadosDeFiltro(estado),
                categoriaId,
                new OrigenAcademico(entidadId, facultadId, asignaturaId, grupoId),
                texto,
                ano,
                cargadoDesde,
                territorioService.municipiosDelRecorte(regionId, departamentoId, municipioId),
                tipoId,
                enviadoDesde,
                publicadoDesde,
                odsDeFiltro(ods));
        return new PagedModel<>(proyectoService
                .todos(UsuarioAutenticado.idActual(), recorte, paginacion(page, size))
                .map(ProyectoDeCatalogoResponse::de));
    }

    /**
     * Los ODS del recorte, rechazando lo que no es un objetivo.
     *
     * <p>El catálogo son diecisiete y está cerrado. Un número fuera de rango no
     * se ignora en silencio —eso devolvería resultados como si el filtro no
     * existiera— sino que se responde 400: es una petición mal formada, y quien
     * la manda tiene que enterarse.
     */
    private static List<Integer> odsDeFiltro(List<Integer> ods) {
        if (ods == null || ods.isEmpty()) {
            return List.of();
        }
        List<Integer> fuera = ods.stream()
                .filter(numero -> numero == null || numero < 1 || numero > 17)
                .toList();
        if (!fuera.isEmpty()) {
            throw new SolicitudInvalidaException(
                    "Estos no son Objetivos de Desarrollo Sostenible: " + fuera);
        }
        return ods.stream().distinct().toList();
    }

    @Operation(summary = "Detalle del proyecto. Dueño, profesor tutor asignado o administrador; ajeno responde 404.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public ProyectoResponse detalle(@PathVariable Long id) {
        return detalleDe(proyectoService.detalle(id, UsuarioAutenticado.idActual()));
    }

    @Operation(summary = "Actualiza la ficha. Solo el dueño y solo en borrador o devuelto.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @PutMapping("/{id}")
    public ProyectoResponse actualizar(
            @PathVariable Long id, @Valid @RequestBody FichaEnviada solicitud) {
        return detalleDe(proyectoService.actualizarFicha(
                id, UsuarioAutenticado.idActual(),
                new EdicionDeFicha(
                        solicitud.comoFicha(),
                        solicitud.grupoId(),
                        solicitud.actualizadoEl(),
                        solicitud.autorizaPublicacion(),
                        pasoDeFiltro(solicitud.pasoGuardado()),
                        solicitud.comoUbicaciones(),
                        solicitud.tutorId())));
    }

    @Operation(summary = "Envía el proyecto a revisión. Exige la ficha mínima completa.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @PostMapping("/{id}/envio")
    public ProyectoResponse enviar(@PathVariable Long id) {
        return detalleDe(proyectoService.enviar(id, UsuarioAutenticado.idActual()));
    }

    @Operation(summary = "Archiva el proyecto (eliminación lógica). Dueño en borrador/devuelto o administrador.")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/{id}/archivado")
    public ProyectoResponse archivar(@PathVariable Long id) {
        return detalleDe(proyectoService.archivar(id, UsuarioAutenticado.idActual()));
    }

    private ProyectoResponse detalleDe(ProjectEntity proyecto) {
        boolean autoriza = consentimientoRepository.findByProjectId(proyecto.getId())
                .filter(consentimiento -> consentimiento.habilitaPublicacion())
                .isPresent();
        return ProyectoResponse.de(
                proyecto,
                proyectoService.autorPrincipal(proyecto.getId()).orElse(null),
                proyectoService.nombreDelTutor(proyecto.getTutorId()).orElse(null),
                autoriza,
                proyectoService.recibidoEl(proyecto.getId()).orElse(null));
    }

    /** Un estado desconocido es una solicitud mal formada, nunca un 404 de recurso. */
    private static ProjectStatus estadoDeFiltro(String estado) {
        if (estado == null || estado.isBlank()) {
            throw new SolicitudInvalidaException("El estado no puede estar vacío");
        }
        try {
            return ProjectStatus.desdeValorPersistido(estado);
        } catch (IllegalArgumentException desconocido) {
            throw new SolicitudInvalidaException("El estado '" + estado + "' no existe");
        }
    }

    private static BandejaDelAutor bandejaDeFiltro(String bandeja) {
        try {
            return BandejaDelAutor.desdeValor(bandeja);
        } catch (IllegalArgumentException desconocida) {
            throw new SolicitudInvalidaException("La bandeja '" + bandeja + "' no existe");
        }
    }

    /**
     * Ausente deja el marcador donde estaba; presente pero inventado es una
     * petición mal formada y sale por 400. No se corrige por cuenta propia: caer
     * al primer paso ante un valor desconocido escondería el fallo del cliente y
     * el autor solo vería que su borrador «se rebobina» de vez en cuando.
     */
    private static PasoDeBorrador pasoDeFiltro(String paso) {
        if (paso == null) {
            return null;
        }
        try {
            return PasoDeBorrador.desdeValorPersistido(paso);
        } catch (IllegalArgumentException desconocido) {
            throw new SolicitudInvalidaException("El paso '" + paso + "' no existe");
        }
    }

    /**
     * El parámetro {@code estado} puede repetirse: {@code ?estado=aprobado&estado=publicado}.
     *
     * <p>Hace falta porque el catálogo de gestión enseña lo ya validado, y eso son
     * dos estados a la vez —aprobado y publicado—. Filtrar uno y descartar el otro
     * en el cliente rompería el recuento y la paginación, que los calcula el
     * servidor sobre el recorte real.
     *
     * <p>Un solo valor sigue funcionando igual que antes; la lista vacía es «sin
     * filtro de estado».
     */
    private static List<ProjectStatus> estadosDeFiltro(List<String> estados) {
        if (estados == null) {
            return List.of();
        }
        return estados.stream()
                .map(ProyectoController::estadoDeFiltro)
                .distinct()
                .toList();
    }

    private static Pageable paginacion(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), TAMANO_MAXIMO_DE_PAGINA),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
    }

}
