package com.ideario.banco.project.service;

import com.ideario.banco.attachment.service.ConsultaDeAdjuntosService;
import com.ideario.banco.project.domain.ProjectAuthorEntity;
import com.ideario.banco.project.domain.ProjectEntity;
import com.ideario.banco.project.domain.ProjectLocationEntity;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.project.domain.BandejaDelAutor;
import com.ideario.banco.project.domain.ProjectStatusHistoryEntity;
import com.ideario.banco.project.domain.PublicationConsentEntity;
import com.ideario.banco.project.repository.CatalogoRepository;
import com.ideario.banco.project.repository.FilaDeCatalogo;
import com.ideario.banco.project.repository.FilaDeProyectoPropio;
import com.ideario.banco.project.repository.ProjectAuthorRepository;
import com.ideario.banco.project.repository.ProjectRepository;
import com.ideario.banco.project.repository.ProjectStatusHistoryRepository;
import com.ideario.banco.project.repository.PublicationConsentRepository;
import com.ideario.banco.notification.domain.TipoNotificacion;
import com.ideario.banco.notification.service.NotificacionesDelUsuarioService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.shared.error.SesionNoVigenteException;
import com.ideario.banco.shared.error.StateConflictException;
import com.ideario.banco.shared.error.ValidationError;
import com.ideario.banco.taxonomy.service.ConsultaDeTaxonomiaService;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.service.CuentaAutenticable;
import com.ideario.banco.user.service.CuentaService;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ciclo de vida del proyecto (UC-02, UC-04).
 *
 * <p>Este servicio decide <em>quién</em> puede hacer qué y <em>cuándo</em>; la
 * legalidad de cada transición y la propiedad las impone {@link ProjectEntity}.
 * Las dos barreras son deliberadas: si un método nuevo olvidara comprobar, la
 * entidad seguiría rechazando.
 */
@Service
public class ProyectoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProyectoService.class);

    /** Versión del texto de consentimiento vigente (ficha §7.2-F, Ley 1581). */
    static final String VERSION_DE_CONSENTIMIENTO = "tratamiento-datos-v1";

    /** Margen de reintentos al esquivar códigos escritos fuera de la secuencia. */
    private static final int INTENTOS_DE_CODIGO = 50;

    /**
     * RN-012: propuestas simultáneas que un autor puede tener esperando
     * decisión.
     *
     * <p>Es una medida de seguridad, no de producto: sin tope, una cuenta
     * comprometida inunda la bandeja del administrador y deja la validación
     * inoperante. Por eso se aplica en el envío y no solo se avisa en la
     * interfaz.
     */
    static final int MAXIMO_DE_PROPUESTAS_PENDIENTES = 3;

    /**
     * Borradores que una cuenta puede conservar a la vez.
     *
     * <p>No comparte contador con las propuestas pendientes: un borrador es
     * trabajo privado del autor; una propuesta enviada ocupa la cola de
     * validación. Mezclarlos haría que corregir una propuesta devuelta consumiera
     * el cupo destinado a otro riesgo.
     */
    static final int MAXIMO_DE_BORRADORES = 30;

    private final ProjectRepository projectRepository;
    private final ProjectAuthorRepository projectAuthorRepository;
    private final ProjectStatusHistoryRepository historialRepository;
    private final PublicationConsentRepository consentimientoRepository;

    /**
     * Solo lectura, y solo para el catálogo del panel: trae los nombres ya
     * cruzados porque la tarjeta enseña la categoría y el municipio, no sus
     * identificadores. El resto del servicio sigue trabajando con la entidad.
     */
    private final CatalogoRepository catalogoRepository;

    /** Solo cruza la frontera de adjuntos un booleano, nunca su repositorio ni su entidad. */
    private final ConsultaDeAdjuntosService consultaDeAdjuntos;
    private final ConsultaDeTaxonomiaService taxonomia;
    private final CuentaService cuentaService;
    private final NotificacionesDelUsuarioService notificacionesDelUsuario;
    private final com.ideario.banco.geo.service.MunicipioService municipios;

    public ProyectoService(
            ProjectRepository projectRepository,
            ProjectAuthorRepository projectAuthorRepository,
            ProjectStatusHistoryRepository historialRepository,
            PublicationConsentRepository consentimientoRepository,
            CatalogoRepository catalogoRepository,
            ConsultaDeAdjuntosService consultaDeAdjuntos,
            ConsultaDeTaxonomiaService taxonomia,
            CuentaService cuentaService,
            NotificacionesDelUsuarioService notificacionesDelUsuario,
            com.ideario.banco.geo.service.MunicipioService municipios) {
        this.projectRepository = projectRepository;
        this.projectAuthorRepository = projectAuthorRepository;
        this.historialRepository = historialRepository;
        this.consentimientoRepository = consentimientoRepository;
        this.catalogoRepository = catalogoRepository;
        this.consultaDeAdjuntos = consultaDeAdjuntos;
        this.taxonomia = taxonomia;
        this.cuentaService = cuentaService;
        this.notificacionesDelUsuario = notificacionesDelUsuario;
        this.municipios = municipios;
    }

    /**
     * Crea el borrador anclado a su grupo académico. El grupo es obligatorio y
     * debe estar activo: colgar de un grupo desactivado produce un proyecto
     * inalcanzable desde el árbol de la taxonomía.
     */
    @Transactional
    public ProjectEntity crearBorrador(Long autorId, Long grupoId) {
        return crearBorrador(autorId, grupoId, null);
    }

    @Transactional
    public ProjectEntity crearBorrador(Long autorId, Long grupoId, Long tutorId) {
        boolean puedeActuarComoAutor = bloquearCuentaParaEnvioDeAutor(autorId);
        exigirQuePuedeActuarComoAutor(puedeActuarComoAutor);
        exigirCupoDeBorradores(autorId);

        boolean admite = taxonomia.grupoAdmiteProyectos(grupoId).orElseThrow(
                () -> new BusinessRuleViolationException("El grupo académico indicado no existe"));
        if (!admite) {
            throw new BusinessRuleViolationException(
                    "El grupo académico está desactivado y no admite proyectos nuevos");
        }

        CuentaAutenticable autor = cuentaService.buscarPorId(autorId).orElseThrow(
                () -> new ResourceNotFoundException("El autor no existe"));
        exigirQuePuedeSerAutor(autor);
        Long tutorEfectivo = tutorId;
        if (tutorEfectivo == null && autor.rol() == RoleName.ESTUDIANTE) {
            tutorEfectivo = cuentaService.tutorDelPerfil(autorId)
                    .filter(id -> !id.equals(autorId) && cuentaService.esProfesorVigente(id))
                    .orElse(null);
        }
        if (tutorEfectivo != null) {
            exigirTutorValido(tutorEfectivo, autorId);
        }

        ProjectEntity proyecto = ProjectEntity.crearBorrador(generarCodigo(), autorId);
        proyecto.anclarEnGrupo(grupoId);
        proyecto.anclarTutorInicial(tutorEfectivo);
        ProjectEntity guardado = projectRepository.save(proyecto);

        projectAuthorRepository.save(
                ProjectAuthorEntity.vincular(guardado.getId(), autorId, autor.nombre(), true));
        historialRepository.save(ProjectStatusHistoryEntity.registrar(
                guardado.getId(), autorId, null, ProjectStatus.BORRADOR));
        return conUbicacionesCargadas(guardado);
    }

    /**
     * RN-004: solo el borrador y el devuelto admiten edición. Se busca por
     * identificador <em>y</em> dueño, así que un proyecto ajeno es 404; llegar
     * aquí ya significa ser el dueño, y por eso el rechazo posterior solo puede
     * deberse al estado.
     *
     * <p>El paso del formulario se escribe <strong>por aquí</strong> y no por un
     * endpoint suyo. Es la misma fila, y dos caminos de escritura serían dos
     * comprobaciones de concurrencia sobre el mismo registro: navegar por el
     * formulario mientras se guarda acabaría o pisando el contenido o rechazando
     * el guardado por un conflicto que el propio usuario provocó sin tocar nada.
     * Con un solo camino, contenido y marcador entran en la misma transacción y
     * no pueden discrepar.
     */
    @Transactional
    public ProjectEntity actualizarFicha(Long proyectoId, Long autorId, EdicionDeFicha edicion) {

        Objects.requireNonNull(edicion, "edicion");
        Long grupoId = edicion.grupoId();

        boolean puedeActuarComoAutor = bloquearCuentaParaMutacionDeAutor(autorId);
        ProjectEntity proyecto = propioBloqueadoONoEncontrado(proyectoId, autorId);
        exigirQuePuedeActuarComoAutor(puedeActuarComoAutor);
        if (!proyecto.esEditablePor(autorId)) {
            throw new StateConflictException(
                    "Un proyecto en estado " + proyecto.getStatus().valorPersistido()
                            + " no se puede editar");
        }
        // Cerrado por defecto: quien guarda tiene que declarar **qué versión
        // leyó**. Omitir el dato no es «no me importa la concurrencia», es no
        // haber leído nada, y entonces no hay forma de saber si se está pisando
        // el trabajo de otra sesión. Antes bastaba con no mandarlo para saltarse
        // la comprobación entera: el cliente de Angular siempre lo manda, pero
        // cualquier otro consumidor —un script, una app, una integración—
        // sobrescribía en silencio.
        //
        // Se compara REDONDEADA a microsegundos y no con `.equals()` a secas.
        // `updated_at` es `TIMESTAMPTZ`; `@LastModifiedDate` pone un
        // `Instant.now()` en memoria con precisión de nanosegundo, y esa es la
        // cifra que viaja tal cual al cliente en la respuesta del guardado
        // anterior. La siguiente vez que el cliente manda ese mismo valor, aquí
        // se compara contra una entidad releída de la base, y el nanosegundo
        // sobrante nunca puede coincidir tal cual: cada guardado quedaba en
        // conflicto consigo mismo.
        //
        // La primera corrección truncaba (cortaba el sobrante) y seguía
        // fallando la mitad de las veces: medido en este mismo proyecto,
        // `...795500` nanosegundos se guardó en Postgres como `...796`
        // microsegundos, no como `...795`. Postgres REDONDEA al guardar en la
        // columna, no trunca —es su comportamiento documentado para
        // `TIMESTAMPTZ`—, así que truncar en Java compara contra un número que
        // la base nunca llegó a escribir. `redondeadoAMicrosegundo` reproduce
        // esa misma regla antes de comparar.
        //
        // El `null` se comprueba APARTE: quien omite `actualizadoEl` no declaró
        // ninguna versión, y redondear `null` revienta con
        // `NullPointerException` y contesta 500 en vez del 409 que este método
        // lleva documentando desde arriba. Un cliente sin versión sigue
        // tratándose como el conflicto que es.
        if (edicion.actualizadoEl() == null
                || !proyecto.getUpdatedAt()
                        .equals(redondeadoAMicrosegundo(edicion.actualizadoEl()))) {
            throw new StateConflictException(
                    "El proyecto cambió en otra sesión. Recarga antes de guardar tus cambios");
        }
        if (grupoId != null && !grupoId.equals(proyecto.getGroupId())) {
            boolean admite = taxonomia.grupoAdmiteProyectos(grupoId).orElseThrow(
                    () -> new BusinessRuleViolationException(
                            "El grupo académico indicado no existe"));
            if (!admite) {
                throw new BusinessRuleViolationException(
                        "El grupo académico está desactivado y no admite proyectos");
            }
            proyecto.cambiarGrupo(grupoId, autorId);
        }
        if (edicion.tutorId() != null && !edicion.tutorId().equals(proyecto.getTutorId())) {
            exigirTutorValido(edicion.tutorId(), autorId);
            proyecto.asignarTutor(edicion.tutorId(), autorId);
        }
        proyecto.actualizarFicha(edicion.ficha(), autorId);
        exigirMunicipiosDelCatalogo(edicion.ubicaciones());
        proyecto.reemplazarUbicaciones(edicion.ubicaciones(), autorId);
        proyecto.marcarPaso(edicion.paso(), autorId);
        registrarConsentimiento(proyectoId, autorId, edicion.autorizaPublicacion());
        return conUbicacionesCargadas(proyecto);
    }

    /**
     * Deja cargados los lugares del proyecto antes de que la transacción se
     * cierre.
     *
     * <p>La respuesta del detalle se arma en el controlador, ya fuera de la
     * sesión de Hibernate, y {@code locations} es una colección perezosa: sin
     * esto la petición muere con {@code LazyInitializationException} y el autor
     * ve un 500. No se resuelve poniéndola en EAGER —cargaría los lugares en
     * cada consulta que toque un proyecto, también donde no se miran— ni
     * confiando en `open-in-view`, que en esta aplicación no cubre la respuesta.
     *
     * <p>Va en un solo método y no repetido en cada retorno para que el próximo
     * camino que devuelva un proyecto no tenga que acordarse.
     *
     * <p><strong>Se fuerza con `size()` y no con `Hibernate.initialize()`.</strong>
     * Aquel recibiría el {@code Collections.unmodifiableList} que devuelve la
     * entidad, que no es la colección persistente, así que comprueba el tipo, no
     * reconoce nada que inicializar y <em>no hace nada</em> — sin error, sin
     * aviso, y la petición sigue muriendo más adelante. `size()` sí atraviesa el
     * envoltorio hasta la colección de Hibernate y la carga.
     */
    private ProjectEntity conUbicacionesCargadas(ProjectEntity proyecto) {
        proyecto.getLocations().size();
        return proyecto;
    }

    /**
     * Que cada ubicación apunte a un municipio que existe.
     *
     * <p>Sin esto, un identificador inventado llega hasta la restricción de
     * clave foránea y sale como 500: el autor vería «error del servidor» por un
     * dato suyo que puede corregir. Se comprueban todas de una vez y el mensaje
     * los nombra, para no obligar a descubrirlos de uno en uno.
     */
    private void exigirMunicipiosDelCatalogo(
            java.util.List<com.ideario.banco.project.domain.UbicacionDeProyecto> ubicaciones) {
        if (ubicaciones == null || ubicaciones.isEmpty()) {
            return;
        }
        var faltantes = municipios.idsInexistentes(
                ubicaciones.stream()
                        .map(com.ideario.banco.project.domain.UbicacionDeProyecto::municipioId)
                        .toList());
        if (!faltantes.isEmpty()) {
            throw new BusinessRuleViolationException(
                    "Estas ubicaciones apuntan a un municipio que no existe: " + faltantes);
        }
    }

    /**
     * UC-02 paso 5 y UC-04 paso 3. Valida la ficha mínima (Planeación §7.3)
     * antes de mover el estado y devuelve de una vez todo lo que falta.
     */
    @Transactional
    public ProjectEntity enviar(Long proyectoId, Long autorId) {
        boolean puedeActuarComoAutor = bloquearCuentaParaEnvioDeAutor(autorId);
        ProjectEntity proyecto = propioBloqueadoONoEncontrado(proyectoId, autorId);
        exigirQuePuedeActuarComoAutor(puedeActuarComoAutor);
        ProjectStatus anterior = proyecto.getStatus();

        if (!anterior.permiteTransicionA(ProjectStatus.ENVIADO)) {
            throw new StateConflictException(
                    "Un proyecto en estado " + anterior.valorPersistido() + " no se puede enviar");
        }

        // Ambas se comprueban antes que la ficha: si el autor ya no puede
        // enviar, listarle campos que corregir lo mandaría a trabajar en balde.
        exigirCupoDePropuestas(autorId);

        List<ValidationError> faltantes = camposQueFaltan(proyecto);
        if (!faltantes.isEmpty()) {
            throw new FichaIncompletaException(faltantes);
        }

        proyecto.cambiarEstado(ProjectStatus.ENVIADO, ProjectStatus.Actor.AUTOR);

        // El proyecto acaba de entrar a la bandeja: se avisa al administrador y,
        // si el estudiante asignó un profesor tutor vigente, también a ese docente
        // en la misma transacción.
        notificacionesDelUsuario.avisarSobreProyecto(
                cuentaService.idsConRol(RoleName.ADMINISTRADOR),
                TipoNotificacion.PROYECTO_EN_BANDEJA, proyectoId);
        if (proyecto.getTutorId() != null && cuentaService.esProfesorVigente(proyecto.getTutorId())) {
            notificacionesDelUsuario.avisarSobreProyecto(
                    List.of(proyecto.getTutorId()),
                    TipoNotificacion.PROYECTO_EN_BANDEJA, proyectoId);
        }
        historialRepository.save(ProjectStatusHistoryEntity.registrar(
                proyectoId, autorId, anterior, ProjectStatus.ENVIADO));
        return conUbicacionesCargadas(proyecto);
    }

    /**
     * UC-03: el revisor (administrador o profesor tutor asignado) toma el
     * proyecto para revisarlo. Es opcional en el ciclo —se puede decidir
     * directamente desde `enviado`— y solo señala que alguien ya lo está mirando.
     */
    @Transactional
    public ProjectStatus tomarParaRevision(Long proyectoId, Long revisorId) {
        return transicionDeRevision(
                proyectoId, revisorId, ProjectStatus.EN_REVISION, false).estado();
    }

    /**
     * Aplica el cambio de estado de una decisión de revisión (administrador o
     * profesor tutor asignado) y deja la fila del historial. No registra la
     * revisión ni la observación: eso lo compone el módulo `review`.
     */
    @Transactional
    public ProjectStatus aplicarDecision(
            Long proyectoId, Long revisorId, ProjectStatus destino) {
        return transicionDeRevision(proyectoId, revisorId, destino, false).estado();
    }

    /**
     * Lo mismo, pero dejando la fila del historial marcada como automática.
     *
     * <p>Las transiciones válidas son <strong>las mismas</strong>: que decida la
     * máquina no le abre atajos por la máquina de estados. Lo único que cambia es
     * que quede constancia de quién decidió, que es lo que permite auditar la
     * fase automática y revertirla si sale mal.
     *
     * @param administradorId quien autorizó el análisis; la columna no admite
     *                        nulos y esta es la persona detrás del movimiento
     */
    @Transactional
    public ProjectStatus aplicarDecisionAutomatica(
            Long proyectoId, Long administradorId, ProjectStatus destino) {
        return transicionAdministrativa(proyectoId, administradorId, destino, true).estado();
    }

    /**
     * RN-006: publicar exige que el autor lo haya autorizado expresamente. Se
     * comprueba antes de tocar el estado para que el 422 sea el de la regla y no
     * un 409 de transición: al administrador hay que decirle que falta el
     * permiso del autor, no que el estado no cuadra.
     */
    @Transactional
    public TransicionRegistrada publicar(Long proyectoId, Long administradorId) {
        bloquearParaAdministracion(proyectoId, administradorId);
        if (consentimientoRepository.findByProjectId(proyectoId)
                .filter(PublicationConsentEntity::habilitaPublicacion).isEmpty()) {
            throw new BusinessRuleViolationException(
                    "El proyecto no se puede publicar sin el consentimiento de publicación "
                            + "del autor");
        }
        return transicionAdministrativa(proyectoId, administradorId, ProjectStatus.PUBLICADO, false);
    }

    /**
     * Retirar es {@code publicado → aprobado}. No se toca el consentimiento: es
     * evidencia de que el autor autorizó en su día, y borrarlo dejaría el
     * historial contando una publicación que nadie habría permitido.
     */
    @Transactional
    public ProjectStatus retirarPublicacion(Long proyectoId, Long administradorId) {
        return transicionAdministrativa(
                proyectoId, administradorId, ProjectStatus.APROBADO, false).estado();
    }

    /**
     * Archivado lógico (RN-007): nunca borra filas ni documentos.
     *
     * <p>Un administrador vigente puede archivar cualquier proyecto que no esté
     * ya archivado. Un autor solo puede archivar sus propios proyectos en estado
     * {@code borrador} o {@code devuelto} —lo que además libera cupo de
     * borradores—; sobre un proyecto ajeno responde 404 (RN-003) y sobre uno ya
     * enviado o decidido responde 409.
     */
    @Transactional
    public ProjectEntity archivar(Long proyectoId, Long actorId) {
        CuentaAutenticable cuenta = cuentaService.buscarPorId(actorId)
                .filter(CuentaAutenticable::puedeAutenticarse)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "La cuenta no tiene acceso vigente"));

        if (cuenta.rol() == RoleName.ADMINISTRADOR) {
            transicionAdministrativa(proyectoId, actorId, ProjectStatus.ARCHIVADO, false);
            return conUbicacionesCargadas(projectRepository.findById(proyectoId)
                    .orElseThrow(ProyectoService::noEncontrado));
        }

        boolean puedeActuarComoAutor = bloquearCuentaParaMutacionDeAutor(actorId);
        ProjectEntity proyecto = propioBloqueadoONoEncontrado(proyectoId, actorId);
        exigirQuePuedeActuarComoAutor(puedeActuarComoAutor);

        ProjectStatus anterior = proyecto.getStatus();
        if (anterior == ProjectStatus.ARCHIVADO) {
            throw new StateConflictException("El proyecto ya está archivado");
        }
        if (!anterior.puedeArchivarsePorAutor()) {
            throw new StateConflictException(
                    "Solo puedes archivar proyectos en borrador o devueltos. "
                            + "Un proyecto en estado " + anterior.valorPersistido()
                            + " solo puede archivarlo un administrador.");
        }

        proyecto.archivarPorAutor(actorId);
        historialRepository.save(ProjectStatusHistoryEntity.registrar(
                proyectoId, actorId, anterior, ProjectStatus.ARCHIVADO));
        return conUbicacionesCargadas(proyecto);
    }

    /**
     * Puerta de lectura para otros módulos: lanza 404 si quien pregunta no es el
     * dueño, el profesor tutor asignado ni administrador. No devuelve la entidad
     * a propósito —{@code ProjectEntity} no sale de este módulo (AGENTS.md §3)—,
     * solo autoriza.
     */
    @Transactional(readOnly = true)
    public void exigirAcceso(Long proyectoId, Long usuarioId) {
        detalle(proyectoId, usuarioId);
    }

    /**
     * Única frontera de lectura para la revisión determinista.
     *
     * <p>La lista de campos faltantes sale del mismo método que bloquea el
     * envío. Exponer el resultado y no volver a escribir las reglas impide que
     * la revisión diga «listo» mientras {@link #enviar} rechaza la ficha —o al
     * revés— el día que cambie un requisito.
     */
    @Transactional(readOnly = true)
    public DatosDeProyectoParaRevision datosParaRevision(
            Long proyectoId, Long usuarioId) {
        ProjectEntity proyecto = detalle(proyectoId, usuarioId);
        return new DatosDeProyectoParaRevision(
                proyecto.getId(),
                proyecto.getOwnerId(),
                proyecto.getCode(),
                proyecto.getTitle(),
                proyecto.getMunicipalityId(),
                proyecto.getValueChainDeclaredAt() != null,
                camposQueFaltan(proyecto),
                java.util.stream.IntStream.range(0, proyecto.getLocations().size())
                        .mapToObj(indice -> ubicacionParaRevision(
                                indice, proyecto.getLocations().get(indice)))
                        .toList());
    }

    private static DatosDeProyectoParaRevision.Ubicacion ubicacionParaRevision(
            int indice, ProjectLocationEntity ubicacion) {
        return new DatosDeProyectoParaRevision.Ubicacion(
                indice,
                ubicacion.getMunicipalityId(),
                ubicacion.getLatitude(),
                ubicacion.getLongitude());
    }

    /**
     * Segunda barrera de toda escritura administrativa. Revalida el permiso en
     * la base y toma el cerrojo que comparten estado y declaración ODS, sin
     * sacar la entidad del módulo.
     */
    @Transactional
    public void bloquearParaAdministracion(Long proyectoId, Long administradorId) {
        exigirAdministradorVigente(administradorId);
        projectRepository.bloquearPorId(proyectoId)
                .orElseThrow(ProyectoService::noEncontrado);
    }

    /**
     * Segunda barrera de revisión (administrador o profesor tutor asignado).
     * Revalida el permiso en la base y toma el cerrojo sobre el proyecto sin
     * sacar {@link ProjectEntity} del módulo.
     */
    @Transactional
    public void bloquearParaRevision(Long proyectoId, Long actorId) {
        bloquearEntidadParaRevision(proyectoId, actorId);
    }

    private ProjectEntity bloquearEntidadParaRevision(Long proyectoId, Long actorId) {
        CuentaAutenticable cuenta = cuentaService.buscarPorId(actorId)
                .filter(CuentaAutenticable::puedeAutenticarse)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "La cuenta no tiene acceso vigente"));

        if (cuenta.rol() == RoleName.ADMINISTRADOR) {
            exigirAdministradorVigente(actorId);
            return projectRepository.bloquearPorId(proyectoId)
                    .orElseThrow(ProyectoService::noEncontrado);
        }
        if (cuenta.rol() == RoleName.PROFESOR) {
            exigirProfesorVigente(actorId);
            ProjectEntity proyecto = projectRepository.bloquearPorId(proyectoId)
                    .orElseThrow(ProyectoService::noEncontrado);
            if (actorId.equals(proyecto.getOwnerId())) {
                LOGGER.warn("Rechazada revisión docente sobre proyecto propio. actor={} proyecto={}",
                        actorId, proyectoId);
                throw new DomainAccessDeniedException(
                        "No puedes revisar ni observar como tutor un proyecto del que eres autor.");
            }
            if (!proyecto.esTutorAsignado(actorId)) {
                // RN-003: un proyecto ajeno de un estudiante no asignado no existe para este profesor.
                throw noEncontrado();
            }
            return proyecto;
        }
        throw new DomainAccessDeniedException(
                "Tu cuenta no tiene permiso para revisar proyectos");
    }

    /**
     * Autoriza una escritura de otro módulo sin sacar {@link ProjectEntity} de
     * esta frontera. El cerrojo se conserva hasta que el llamador termine su
     * transacción: el envío no puede adelantarse entre comprobar el estado y
     * escribir una declaración ODS o un adjunto.
     */
    @Transactional
    public void bloquearParaEdicion(Long proyectoId, Long autorId) {
        boolean puedeActuarComoAutor = bloquearCuentaParaMutacionDeAutor(autorId);
        ProjectEntity proyecto = propioBloqueadoONoEncontrado(proyectoId, autorId);
        exigirQuePuedeActuarComoAutor(puedeActuarComoAutor);
        if (!proyecto.esEditablePor(autorId)) {
            throw new StateConflictException(
                    "Un proyecto en estado " + proyecto.getStatus().valorPersistido()
                            + " no admite edición");
        }
    }

    @Transactional(readOnly = true)
    public boolean requiereDeclaracionOds(Long proyectoId) {
        return projectRepository.findById(proyectoId)
                .map(ProjectEntity::isSdgDeclarationRequired)
                .orElseThrow(ProyectoService::noEncontrado);
    }

    /**
     * Ficha del proyecto con los nombres del contrato, para el análisis.
     *
     * <p>Devuelve un mapa y no la entidad porque {@code ProjectEntity} no sale
     * de este módulo (AGENTS.md §3), y porque el análisis necesita justamente
     * los nombres que el frontend usa: así un hallazgo que cite `metodologia`
     * lleva al usuario a ese control de la ficha.
     */
    @Transactional(readOnly = true)
    public java.util.Map<String, String> fichaParaAnalisis(Long proyectoId) {
        ProjectEntity proyecto = projectRepository.findById(proyectoId)
                .orElseThrow(ProyectoService::noEncontrado);

        java.util.Map<String, String> ficha = new java.util.LinkedHashMap<>();
        ficha.put("titulo", proyecto.getTitle());
        ficha.put("resumen", proyecto.getSummary());
        ficha.put("planteamientoProblema", proyecto.getProblemStatement());
        ficha.put("justificacion", proyecto.getJustification());
        ficha.put("objetivoGeneral", proyecto.getGeneralObjective());
        ficha.put("objetivosEspecificos", proyecto.getSpecificObjectives().isEmpty()
                ? null : String.join("\n", proyecto.getSpecificObjectives()));
        ficha.put("metodologia", proyecto.getMethodology());
        ficha.put("impacto", proyecto.getImpact());
        ficha.put("palabrasClave", proyecto.getKeywords().isEmpty()
                ? null : String.join(", ", proyecto.getKeywords()));
        return ficha;
    }

    /**
     * Facultad a la que cuelga el proyecto por su grupo académico, para resolver
     * el modo de análisis. Vacío si el proyecto no está anclado.
     */
    @Transactional(readOnly = true)
    public Optional<Long> facultadDe(Long proyectoId) {
        return projectRepository.findById(proyectoId)
                .map(ProjectEntity::getGroupId)
                .flatMap(taxonomia::facultadDelGrupo);
    }

    /** Dueño del proyecto, para dirigirle un aviso. Vacío si el proyecto no existe. */
    @Transactional(readOnly = true)
    public Optional<Long> duenoDe(Long proyectoId) {
        return projectRepository.findById(proyectoId).map(ProjectEntity::getOwnerId);
    }

    /** Destinatario de los avisos del proyecto. Vacío si el dueño ya no existe. */
    @Transactional(readOnly = true)
    public Optional<String> correoDelDueno(Long proyectoId) {
        return projectRepository.findById(proyectoId)
                .flatMap(proyecto -> cuentaService.buscarPorId(proyecto.getOwnerId()))
                .map(CuentaAutenticable::correo);
    }

    /**
     * Deshace una decisión ya tomada: el proyecto vuelve a {@code en_revision}.
     *
     * <p>La transición se valida contra la máquina de estados como cualquier
     * otra, con {@code Actor.NIVEL_SUPERIOR}: no se esquiva. Quién puede
     * revertir lo decide el módulo `review` antes de llegar aquí; este servicio
     * garantiza que el movimiento sea legal y que quede registrado como
     * reversión y no como una decisión más.
     *
     * @param autorDeLaDecision quien había decidido; va al historial para que la
     *                          auditoría no pierda de quién era lo deshecho
     */
    @Transactional
    public ProjectStatus revertirDecision(
            Long proyectoId, Long actorId, Long autorDeLaDecision, String motivo) {

        exigirAdministradorVigente(actorId);
        ProjectEntity proyecto = projectRepository.bloquearPorId(proyectoId)
                .orElseThrow(ProyectoService::noEncontrado);
        ProjectStatus anterior = proyecto.getStatus();

        if (!anterior.admiteReversion()) {
            throw new StateConflictException(
                    "Un proyecto en estado " + anterior.valorPersistido()
                            + " no tiene ninguna decisión que revertir");
        }

        proyecto.revertirDecision(ProjectStatus.Actor.NIVEL_SUPERIOR);
        ProjectStatus destino = proyecto.getStatus();

        // Deshacer una decisión sobre un proyecto propio también es autorrevisión.
        // Aquí no hace falta la barrera del 403: revertir ya es exclusivo del nivel
        // superior y `review` lo comprueba antes de llamar. Lo que falta es la
        // marca, porque sin ella el camino de la reversión sería el único por el
        // que alguien mueve lo suyo sin que la auditoría lo distinga.
        ProjectStatusHistoryEntity fila = ProjectStatusHistoryEntity.registrarReversion(
                proyectoId, actorId, anterior, destino, autorDeLaDecision, motivo);
        historialRepository.save(
                actorId.equals(proyecto.getOwnerId()) ? fila.comoAutorrevision() : fila);
        return destino;
    }

    private TransicionRegistrada transicionAdministrativa(
            Long proyectoId, Long administradorId, ProjectStatus destino, boolean automatica) {

        exigirAdministradorVigente(administradorId);
        ProjectEntity proyecto = projectRepository.bloquearPorId(proyectoId)
                .orElseThrow(ProyectoService::noEncontrado);

        // Antes que el estado: a quien no puede tocar este proyecto se le
        // responde por eso, no por en qué punto del circuito está.
        //
        // Ser autor es ser el `owner`. Hoy es exacto: `project_authors` se escribe
        // en un único sitio —`crearBorrador`, una fila, el dueño— y no hay forma
        // de añadir coautores. QUIEN AÑADA COAUTORES TIENE QUE VOLVER AQUÍ: en
        // cuanto esa tabla pueda contener a alguien más, un coautor administrador
        // decidiría sobre su propio proyecto sin que esta línea se entere.
        boolean autorrevision = administradorId.equals(proyecto.getOwnerId());
        if (autorrevision) {
            exigirNivelSuperiorParaDecidirSobreLoPropio(proyectoId, administradorId);
        }

        ProjectStatus anterior = proyecto.getStatus();
        if (!anterior.permiteTransicionA(destino)) {
            throw new StateConflictException(
                    "Un proyecto en estado " + anterior.valorPersistido()
                            + " no admite pasar a " + destino.valorPersistido());
        }

        proyecto.cambiarEstado(destino, ProjectStatus.Actor.ADMINISTRADOR);
        ProjectStatusHistoryEntity fila = automatica
                ? ProjectStatusHistoryEntity.registrarAutomatica(
                        proyectoId, administradorId, anterior, destino)
                : ProjectStatusHistoryEntity.registrar(
                        proyectoId, administradorId, anterior, destino);
        ProjectStatusHistoryEntity historial = historialRepository.save(
                autorrevision ? fila.comoAutorrevision() : fila);
        return new TransicionRegistrada(destino, historial.getId());
    }

    private TransicionRegistrada transicionDeRevision(
            Long proyectoId, Long revisorId, ProjectStatus destino, boolean automatica) {

        CuentaAutenticable cuenta = cuentaService.buscarPorId(revisorId)
                .filter(CuentaAutenticable::puedeAutenticarse)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "La cuenta no tiene acceso vigente"));

        if (cuenta.rol() == RoleName.ADMINISTRADOR) {
            return transicionAdministrativa(proyectoId, revisorId, destino, automatica);
        }
        if (cuenta.rol() != RoleName.PROFESOR) {
            throw new DomainAccessDeniedException(
                    "Tu cuenta no tiene permiso para revisar proyectos");
        }
        if (destino != ProjectStatus.EN_REVISION
                && destino != ProjectStatus.DEVUELTO
                && destino != ProjectStatus.APROBADO
                && destino != ProjectStatus.RECHAZADO) {
            throw new DomainAccessDeniedException(
                    "Solo un administrador puede ejecutar la transición a "
                            + destino.valorPersistido());
        }

        ProjectEntity proyecto = bloquearEntidadParaRevision(proyectoId, revisorId);
        ProjectStatus anterior = proyecto.getStatus();
        if (!anterior.permiteTransicionA(destino)) {
            throw new StateConflictException(
                    "Un proyecto en estado " + anterior.valorPersistido()
                            + " no admite pasar a " + destino.valorPersistido());
        }

        proyecto.cambiarEstado(destino, ProjectStatus.Actor.ADMINISTRADOR);
        ProjectStatusHistoryEntity fila = ProjectStatusHistoryEntity.registrar(
                proyectoId, revisorId, anterior, destino);
        ProjectStatusHistoryEntity historial = historialRepository.save(fila);
        return new TransicionRegistrada(destino, historial.getId());
    }

    /**
     * El dueño ve el suyo; el administrador vigente, cualquiera; un profesor
     * vigente ve los suyos y los de sus estudiantes asignados. Un tercero, 404.
     */
    @Transactional(readOnly = true)
    public ProjectEntity detalle(Long proyectoId, Long usuarioId) {
        CuentaAutenticable cuenta = cuentaService.buscarPorId(usuarioId)
                .filter(CuentaAutenticable::puedeAutenticarse)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "La cuenta no tiene acceso vigente"));

        if (cuenta.rol() == RoleName.ADMINISTRADOR) {
            exigirAdministradorVigenteSoloLectura(usuarioId);
            return conUbicacionesCargadas(projectRepository.findById(proyectoId)
                    .orElseThrow(ProyectoService::noEncontrado));
        }
        if (cuenta.rol() == RoleName.PROFESOR) {
            ProjectEntity proyecto = projectRepository.findById(proyectoId)
                    .orElseThrow(ProyectoService::noEncontrado);
            if (usuarioId.equals(proyecto.getOwnerId())) {
                return conUbicacionesCargadas(proyecto);
            }
            if (proyecto.esTutorAsignado(usuarioId)
                    && cuentaService.esProfesorVigente(usuarioId)) {
                return conUbicacionesCargadas(proyecto);
            }
            throw noEncontrado();
        }
        return conUbicacionesCargadas(propioONoEncontrado(proyectoId, usuarioId));
    }

    @Transactional
    public Page<FilaDeProyectoPropio> mios(
            Long autorId, BandejaDelAutor bandeja,
            FiltroDeCatalogo recorte, Pageable paginacion) {

        exigirQuePuedeActuarComoAutor(bloquearCuentaParaLecturaDeAutor(autorId));
        FiltroDeProyectosPropios filtro = new FiltroDeProyectosPropios(
                autorId, bandeja, recorte);
        List<FilaDeProyectoPropio> filas = catalogoRepository.paginaDelAutor(
                filtro, paginacion.getPageSize(), paginacion.getOffset());
        return new PageImpl<>(
                filas, paginacion, catalogoRepository.totalDelAutor(filtro));
    }

    /** Cupo privado de borradores; nunca cuenta filas de otra cuenta. */
    @Transactional
    public CupoDeBorradores cupoDeBorradores(Long autorId) {
        exigirQuePuedeActuarComoAutor(bloquearCuentaParaLecturaDeAutor(autorId));
        return new CupoDeBorradores(
                Math.toIntExact(projectRepository.countByOwnerIdAndStatus(
                        autorId, ProjectStatus.BORRADOR)),
                MAXIMO_DE_BORRADORES);
    }

    /** Listado del administrador con filtros opcionales combinables. */
    @Transactional
    public Page<FilaDeCatalogo> todos(
            Long administradorId, FiltroDeCatalogo recorte, Pageable paginacion) {

        // La anotación del controlador deja pasar al rol; quien comprueba que la
        // cuenta sigue siendo administradora es esto, por identidad y contra su
        // fila. Un permiso que viaja en el token sobrevive a que se le retire.
        exigirAdministradorVigente(administradorId);

        List<FilaDeCatalogo> filas = catalogoRepository.pagina(
                recorte, paginacion.getPageSize(), paginacion.getOffset());
        return new PageImpl<>(filas, paginacion, catalogoRepository.total(recorte));
    }

    /** Proyectos de los estudiantes asignados a este profesor tutor. */
    @Transactional
    public Page<FilaDeCatalogo> tutorados(
            Long profesorId, FiltroDeCatalogo recorte, Pageable paginacion) {
        exigirProfesorVigente(profesorId);
        List<FilaDeCatalogo> filas = catalogoRepository.paginaDeTutorados(
                profesorId, recorte, paginacion.getPageSize(), paginacion.getOffset());
        return new PageImpl<>(
                filas, paginacion, catalogoRepository.totalDeTutorados(profesorId, recorte));
    }

    @Transactional(readOnly = true)
    public Optional<String> nombreDelTutor(Long tutorId) {
        if (tutorId == null) {
            return Optional.empty();
        }
        return cuentaService.buscarPorId(tutorId).map(CuentaAutenticable::nombre);
    }

    @Transactional(readOnly = true)
    public Optional<Instant> recibidoEl(Long proyectoId) {
        return historialRepository.primerEnvio(proyectoId, ProjectStatus.ENVIADO);
    }

    @Transactional(readOnly = true)
    public Optional<String> autorPrincipal(Long proyectoId) {
        return projectAuthorRepository.findByProjectIdAndPrincipalTrue(proyectoId)
                .map(ProjectAuthorEntity::getAuthorName);
    }

    /**
     * Ficha mínima obligatoria del MVP (Planeación §7.3). Se acumulan todos los
     * incumplimientos; el nombre del campo es el del contrato del frontend para
     * que pueda marcar el control exacto.
     */
    private List<ValidationError> camposQueFaltan(ProjectEntity proyecto) {
        List<ValidationError> faltantes = new ArrayList<>();
        exigirTexto(faltantes, "titulo", proyecto.getTitle(), "El título es obligatorio");
        exigirPresente(faltantes, "tipo", proyecto.getProjectTypeId(),
                "El tipo de proyecto es obligatorio");
        exigirPresente(faltantes, "categoria", proyecto.getCategoryId(),
                "La categoría es obligatoria");
        exigirTexto(faltantes, "resumen", proyecto.getSummary(), "El resumen es obligatorio");
        exigirTexto(faltantes, "planteamientoProblema", proyecto.getProblemStatement(),
                "El planteamiento del problema es obligatorio");
        exigirTexto(faltantes, "objetivoGeneral", proyecto.getGeneralObjective(),
                "El objetivo general es obligatorio");

        if (proyecto.getSpecificObjectives().isEmpty()) {
            faltantes.add(new ValidationError(
                    "objetivosEspecificos", "Se exige al menos un objetivo específico"));
        }
        exigirTexto(faltantes, "metodologia", proyecto.getMethodology(),
                "La metodología es obligatoria");
        if (proyecto.getKeywords().isEmpty()) {
            faltantes.add(new ValidationError(
                    "palabrasClave", "Se exige al menos una palabra clave"));
        }
        if (autorPrincipal(proyecto.getId()).isEmpty()) {
            faltantes.add(new ValidationError("autorPrincipal", "El proyecto exige un autor principal"));
        }
        if (!consultaDeAdjuntos.tieneVigentes(proyecto.getId())) {
            faltantes.add(new ValidationError(
                    "documentoPrincipal", "Se exige adjuntar al menos el documento principal"));
        }
        if (consentimientoRepository.findByProjectId(proyecto.getId())
                .filter(PublicationConsentEntity::habilitaPublicacion).isEmpty()) {
            faltantes.add(new ValidationError("autorizaPublicacion",
                    "Se exige la autorización de publicación y tratamiento de datos"));
        }
        return faltantes;
    }

    /** Escalares de una transición para que otros módulos enlacen su auditoría. */
    public record TransicionRegistrada(ProjectStatus estado, Long historialId) {
    }

    /**
     * El consentimiento es inmutable una vez otorgado: es evidencia con fecha,
     * autor y versión del texto (Planeación §19.7). Por eso solo se crea si no
     * existía, y retirarlo no es borrar la fila.
     */
    private void registrarConsentimiento(Long proyectoId, Long autorId, boolean autoriza) {
        if (!autoriza || consentimientoRepository.findByProjectId(proyectoId).isPresent()) {
            return;
        }
        consentimientoRepository.save(PublicationConsentEntity.otorgar(
                proyectoId, autorId, VERSION_DE_CONSENTIMIENTO));
    }

    /**
     * `nextval` no repite valores entre transacciones concurrentes, así que la
     * unicidad está garantizada. El bucle solo salta los códigos que el
     * sembrador de demostración escribió sin pasar por la secuencia.
     */
    private String generarCodigo() {
        int ano = Instant.now().atZone(ZoneOffset.UTC).getYear();
        for (int intento = 0; intento < INTENTOS_DE_CODIGO; intento++) {
            String codigo = String.format(
                    "PRY-%d-%04d", ano, projectRepository.siguienteConsecutivoDeCodigo());
            if (!projectRepository.existsByCode(codigo)) {
                return codigo;
            }
        }
        throw new IllegalStateException(
                "No se pudo generar un código de proyecto libre tras " + INTENTOS_DE_CODIGO + " intentos");
    }

    /**
     * Quién puede figurar como autor. El rol de autor —estudiante o profesor—
     * lo permite siempre; el de administrador, solo si la cuenta lleva la marca
     * de nivel superior.
     *
     * <p>Es la decisión del 28-jul: el propietario del software accede a todo el
     * sistema, incluido proponer. Un administrador corriente no, y no por
     * desconfianza sino porque proponer y decidir son funciones distintas: quien
     * las ejerce las dos deja de ser un revisor independiente.
     *
     * <p>La marca se lee de la fila que devuelve {@code CuentaService}, nunca de
     * una autoridad del token: el rol de un nivel superior es ADMINISTRADOR como
     * el de cualquier otro, así que {@code @PreAuthorize} no puede distinguirlos.
     */
    private static void exigirQuePuedeSerAutor(CuentaAutenticable cuenta) {
        if (cuenta.rol() != RoleName.ADMINISTRADOR || cuenta.nivelSuperior()) {
            return;
        }
        throw new DomainAccessDeniedException(
                "Un administrador no propone proyectos: presentarlos y decidir sobre "
                        + "ellos son funciones distintas y no las ejerce la misma cuenta.");
    }

    /**
     * Decidir sobre un proyecto propio: prohibido salvo al nivel superior.
     *
     * <p>El control correcto aquí no es prohibirlo a todos. Con un equipo de tres
     * personas la separación de funciones no es viable, y lo que prescribe
     * ISO 27001 A.5.3 en ese caso es el control compensatorio: registrar y
     * supervisar. Por eso el nivel superior pasa —y su decisión queda marcada en
     * las dos tablas y avisada a los demás propietarios— mientras que a un
     * administrador corriente se le cierra la puerta.
     *
     * <p>Hoy ningún administrador corriente puede ser autor, porque
     * {@link #exigirQuePuedeSerAutor} no lo deja crear. Esta comprobación es la
     * segunda barrera: si mañana se abre la creación a más roles, la regla ya
     * está puesta y no hay que acordarse de añadirla.
     */
    private void exigirNivelSuperiorParaDecidirSobreLoPropio(Long proyectoId, Long actorId) {
        if (cuentaService.esNivelSuperior(actorId)) {
            return;
        }
        // El intento queda registrado aunque se rechace: un rechazo silencioso no
        // deja rastro de que alguien lo probó.
        LOGGER.warn("Rechazada una decisión sobre proyecto propio. actor={} proyecto={}",
                actorId, proyectoId);
        throw new DomainAccessDeniedException(
                "No puedes decidir sobre un proyecto del que eres autor. "
                        + "Debe revisarlo otro administrador.");
    }

    private boolean bloquearCuentaParaMutacionDeAutor(Long autorId) {
        return cuentaService.bloquearPermisoDeAutorVigente(autorId)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "Tu cuenta no puede modificar proyectos"));
    }

    private boolean bloquearCuentaParaEnvioDeAutor(Long autorId) {
        return cuentaService.bloquearPermisoDeEnvioVigenteExclusivo(autorId)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "Tu cuenta no puede crear ni enviar proyectos"));
    }

    /**
     * Una cuenta total o lógicamente suspendida ya no tiene una sesión vigente:
     * aunque el JWT anterior siga firmado, la fila manda y la lectura responde
     * con el mismo 401 genérico que una sesión revocada. Un rol vigente que no
     * puede ser autor sí es un problema de autorización y conserva el 403.
     */
    private boolean bloquearCuentaParaLecturaDeAutor(Long autorId) {
        return cuentaService.bloquearPermisoDeAutorVigente(autorId)
                .orElseThrow(() -> new SesionNoVigenteException(
                        "La sesión ya no tiene acceso vigente"));
    }

    private static void exigirQuePuedeActuarComoAutor(boolean permitido) {
        if (!permitido) {
            throw new DomainAccessDeniedException(
                    "Un administrador corriente no puede actuar como autor de proyectos");
        }
    }

    private void exigirAdministradorVigente(Long administradorId) {
        if (!cuentaService.bloquearAdministradorVigente(administradorId)) {
            throw new DomainAccessDeniedException(
                    "La cuenta no tiene permiso administrativo vigente");
        }
    }

    private void exigirAdministradorVigenteSoloLectura(Long administradorId) {
        if (!cuentaService.esAdministradorVigente(administradorId)) {
            throw new DomainAccessDeniedException(
                    "La cuenta no tiene permiso administrativo vigente");
        }
    }

    private void exigirProfesorVigente(Long profesorId) {
        if (!cuentaService.bloquearProfesorVigente(profesorId)) {
            throw new DomainAccessDeniedException(
                    "La cuenta no tiene permiso docente vigente");
        }
    }

    private void exigirTutorValido(Long tutorId, Long autorId) {
        if (tutorId.equals(autorId)) {
            throw new BusinessRuleViolationException(
                    "No puedes asignarte a ti mismo como profesor tutor del proyecto");
        }
        if (!cuentaService.esProfesorVigente(tutorId)) {
            throw new BusinessRuleViolationException(
                    "El profesor tutor seleccionado no existe o no tiene cuenta docente vigente");
        }
    }

    /**
     * RN-012. El proyecto que se está enviando no cuenta: viene de borrador o
     * devuelto, que no son estados pendientes de decisión.
     *
     * <p>El mensaje enumera las tres salidas reales —esperar, corregir un
     * devuelto o archivar— porque un tope sin salida indicada deja al autor sin
     * saber qué hacer y acaba en soporte.
     */
    private void exigirCupoDePropuestas(Long autorId) {
        long pendientes = projectRepository.countByOwnerIdAndStatusIn(
                autorId, ProjectStatus.pendientesDeDecision());
        if (pendientes >= MAXIMO_DE_PROPUESTAS_PENDIENTES) {
            throw new BusinessRuleViolationException(
                    "Ya tienes " + pendientes + " proyectos esperando decisión, que es el máximo de "
                            + MAXIMO_DE_PROPUESTAS_PENDIENTES + ". Espera a que el administrador "
                            + "resuelva alguno, corrige y reenvía uno devuelto, o pide que archiven "
                            + "el que ya no vayas a continuar.");
        }
    }

    private void exigirCupoDeBorradores(Long autorId) {
        long borradores = projectRepository.countByOwnerIdAndStatus(
                autorId, ProjectStatus.BORRADOR);
        if (borradores >= MAXIMO_DE_BORRADORES) {
            throw new BusinessRuleViolationException(
                    "Ya tienes " + borradores + " borradores, que es el máximo de "
                            + MAXIMO_DE_BORRADORES
                            + ". Envía uno o archiva alguno que ya no vayas a continuar.");
        }
    }

    public record CupoDeBorradores(int borradores, int maximo) {
    }

    private ProjectEntity propioONoEncontrado(Long proyectoId, Long autorId) {
        return projectRepository.findByIdAndOwnerId(proyectoId, autorId)
                .orElseThrow(ProyectoService::noEncontrado);
    }

    private ProjectEntity propioBloqueadoONoEncontrado(Long proyectoId, Long autorId) {
        return projectRepository.bloquearPropio(proyectoId, autorId)
                .orElseThrow(ProyectoService::noEncontrado);
    }

    /** RN-003: un proyecto ajeno no existe para quien pregunta. */
    private static ResourceNotFoundException noEncontrado() {
        return new ResourceNotFoundException("El proyecto no existe");
    }

    /**
     * El mismo redondeo al microsegundo que aplica Postgres al escribir en una
     * columna {@code TIMESTAMPTZ}. Existe solo para comparar la versión que
     * declara el cliente contra {@code updated_at}: en cualquier otro sitio, la
     * precisión de más no le hace daño a nadie y no hay que tocarla.
     *
     * <p>{@link Instant#truncatedTo} no sirve aquí porque trunca —corta el
     * sobrante— y Postgres redondea. Medido en un guardado real:
     * {@code ...795500} nanosegundos se truncaría a {@code ...795} pero la base
     * lo escribió como {@code ...796}. La diferencia es de un microsegundo,
     * pero un microsegundo también es «distinto» para un {@code .equals()}.
     */
    private static Instant redondeadoAMicrosegundo(Instant instante) {
        long microsegundosDelSegundo = Math.round(instante.getNano() / 1_000.0);
        if (microsegundosDelSegundo == 1_000_000L) {
            // El redondeo empujó hasta el siguiente segundo exacto (nano = 0),
            // igual que ...999999600 sube a ...000000 del segundo que sigue.
            return instante.plusSeconds(1).truncatedTo(ChronoUnit.SECONDS);
        }
        return instante.truncatedTo(ChronoUnit.SECONDS).plusNanos(microsegundosDelSegundo * 1_000);
    }

    private static void exigirTexto(
            List<ValidationError> faltantes, String campo, String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            faltantes.add(new ValidationError(campo, mensaje));
        }
    }

    private static void exigirPresente(
            List<ValidationError> faltantes, String campo, Object valor, String mensaje) {
        if (valor == null) {
            faltantes.add(new ValidationError(campo, mensaje));
        }
    }
}
