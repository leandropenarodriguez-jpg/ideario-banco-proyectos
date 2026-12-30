package com.ideario.banco.review.service;

import com.ideario.banco.ods.service.RevisionOdsSolicitada;
import com.ideario.banco.ods.service.ValidacionDeOdsService;
import com.ideario.banco.ods.service.ValidacionOdsPreparada;
import com.ideario.banco.notification.domain.TipoNotificacion;
import com.ideario.banco.notification.service.NotificacionService;
import com.ideario.banco.notification.service.NotificacionesDelUsuarioService;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.review.domain.ProjectObservationEntity;
import com.ideario.banco.review.domain.ProjectReviewEntity;
import com.ideario.banco.review.domain.ReviewDecision;
import com.ideario.banco.review.repository.HistorialRepository;
import com.ideario.banco.review.repository.HistorialRepository.FilaDeAutorrevision;
import com.ideario.banco.review.repository.HistorialRepository.FilaDeHistorial;
import com.ideario.banco.review.repository.HistorialRepository.FilaDeObservacion;
import com.ideario.banco.review.repository.ProjectObservationRepository;
import com.ideario.banco.review.repository.ProjectReviewRepository;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.user.service.CuentaService;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decisión administrativa sobre un proyecto (UC-03).
 *
 * <p>Vive aparte de {@code ProyectoService} porque aquel resuelve el ciclo del
 * autor y este el del administrador; juntarlos haría una clase que decide por
 * los dos. Este servicio es dueño de {@code project_reviews} y
 * {@code project_observations}, y pide a {@code project} el cambio de estado:
 * ninguna entidad ajena cruza la frontera (AGENTS.md §3).
 */
@Service
public class ValidacionService {

    /** RNF §6.3: ningún listado se devuelve sin tope. */
    private static final int MAXIMO_DE_AUTORREVISIONES = 100;

    private final ProyectoService proyectoService;
    private final NotificacionService notificacionService;
    private final NotificacionesDelUsuarioService notificacionesDelUsuario;
    private final ProjectReviewRepository revisionRepository;
    private final ProjectObservationRepository observacionRepository;
    private final HistorialRepository historialRepository;
    private final CuentaService cuentaService;
    private final ValidacionDeOdsService validacionOds;

    public ValidacionService(
            ProyectoService proyectoService,
            NotificacionService notificacionService,
            NotificacionesDelUsuarioService notificacionesDelUsuario,
            ProjectReviewRepository revisionRepository,
            ProjectObservationRepository observacionRepository,
            HistorialRepository historialRepository,
            CuentaService cuentaService,
            ValidacionDeOdsService validacionOds) {
        this.proyectoService = proyectoService;
        this.notificacionService = notificacionService;
        this.notificacionesDelUsuario = notificacionesDelUsuario;
        this.revisionRepository = revisionRepository;
        this.observacionRepository = observacionRepository;
        this.historialRepository = historialRepository;
        this.cuentaService = cuentaService;
        this.validacionOds = validacionOds;
    }

    @Transactional
    public ProjectStatus tomarParaRevision(Long proyectoId, Long administradorId) {
        exigirAdministradorVigente(administradorId);
        return proyectoService.tomarParaRevision(proyectoId, administradorId);
    }

    /**
     * RN-006: exige consentimiento del autor, que se comprueba en `project`.
     *
     * <p>Publicar lo propio también es autorrevisión, y de las de más peso: es lo
     * que deja el proyecto a la vista de cualquiera. Retirar una publicación no
     * se avisa —quita visibilidad en vez de darla, y no hay nada que vigilar en
     * que alguien se esconda a sí mismo—, pero sí queda marcado en el historial.
     */
    @Transactional
    public ProjectStatus publicar(
            Long proyectoId, Long administradorId, RevisionOdsSolicitada revisionOds) {
        exigirAdministradorVigente(administradorId);
        proyectoService.bloquearParaAdministracion(proyectoId, administradorId);
        boolean autorrevision = esProyectoPropio(proyectoId, administradorId);
        ValidacionOdsPreparada validacion = validacionOds.prepararParaPublicacion(
                proyectoId, proyectoService.requiereDeclaracionOds(proyectoId), revisionOds);
        ProyectoService.TransicionRegistrada publicacion =
                proyectoService.publicar(proyectoId, administradorId);
        validacionOds.registrarEnPublicacion(validacion, publicacion.historialId());
        ProjectStatus estado = publicacion.estado();
        avisarAlAutor(proyectoId, estado);
        if (autorrevision) {
            avisarDeLaAutorrevision(proyectoId, administradorId);
        }
        return estado;
    }

    @Transactional
    public ProjectStatus retirarPublicacion(Long proyectoId, Long administradorId) {
        exigirAdministradorVigente(administradorId);
        return proyectoService.retirarPublicacion(proyectoId, administradorId);
    }

    /** Observar no decide: el proyecto no cambia de estado (RF-015). */
    @Transactional
    public FilaDeObservacion observar(Long proyectoId, Long administradorId, String contenido) {
        exigirAdministradorVigente(administradorId);
        proyectoService.bloquearParaAdministracion(proyectoId, administradorId);
        ProjectObservationEntity guardada = observacionRepository.save(
                ProjectObservationEntity.registrar(proyectoId, administradorId, contenido));

        notificacionesDelUsuario.avisarAlAutor(
                proyectoService.duenoDe(proyectoId).orElse(null),
                TipoNotificacion.OBSERVACION_NUEVA, proyectoId);

        return historialRepository.observacionesDe(proyectoId).stream()
                .filter(fila -> fila.id() == guardada.getId())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "La observación recién guardada no se pudo releer"));
    }

    @Transactional
    public List<FilaDeObservacion> observaciones(Long proyectoId, Long usuarioId) {
        proyectoService.exigirAcceso(proyectoId, usuarioId);
        return historialRepository.observacionesDe(proyectoId);
    }

    @Transactional
    public List<FilaDeHistorial> historial(Long proyectoId, Long usuarioId) {
        proyectoService.exigirAcceso(proyectoId, usuarioId);
        return historialRepository.historialDe(proyectoId);
    }

    /**
     * Vista de auditoría: las decisiones que alguien tomó sobre un proyecto suyo.
     *
     * <p>Exclusiva del nivel superior, y comprobada por identidad por la misma
     * razón que la reversión: el {@code @PreAuthorize} del controlador solo puede
     * exigir ADMINISTRADOR, que es lo que también tiene un nivel superior.
     *
     * <p>Que sean ellos y no cualquier administrador no es reservar información:
     * es que el control compensatorio del estándar consiste en que los pares se
     * supervisen, y los pares de un propietario del software son los otros
     * propietarios. Cada uno responde de lo que hacen los demás.
     */
    @Transactional
    public List<FilaDeAutorrevision> autorrevisiones(Long actorId, int limite) {
        exigirAdministradorVigente(actorId);
        if (!cuentaService.esNivelSuperior(actorId)) {
            throw new DomainAccessDeniedException(
                    "La auditoría de autorrevisiones es exclusiva del administrador "
                            + "de nivel superior");
        }
        return historialRepository.autorrevisiones(
                Math.min(Math.max(limite, 1), MAXIMO_DE_AUTORREVISIONES));
    }

    /**
     * Decisión de una persona. Una decisión a medias dejaría el proyecto movido
     * sin constancia de quién lo movió ni por qué, que es justo lo que RN-008
     * impide, así que todo lo que la compone comparte transacción.
     */
    @Transactional
    public ProjectStatus decidir(
            Long proyectoId, Long administradorId, ReviewDecision decision,
            String observacion, RevisionOdsSolicitada revisionOds) {
        exigirAdministradorVigente(administradorId);
        return aplicar(proyectoId, administradorId, decision, observacion, null, revisionOds);
    }

    /**
     * Decisión tomada por el análisis (bloque 2.A, modo automático).
     *
     * <p>Pasa por el mismo camino que la humana —mismas transiciones, misma
     * exigencia de explicación al devolver, mismos avisos al autor— y solo se
     * distingue en que queda marcada. Un atajo aquí sería una vía por la que la
     * máquina podría mover proyectos donde una persona no puede.
     *
     * <p>El parámetro es un <strong>booleano</strong> y no una
     * {@link ReviewDecision} a propósito: así el rechazo automático no es una
     * opción que haya que prohibir, sino una que no se puede expresar. Rechazar
     * es terminal —solo un nivel superior lo deshace— y cerrarle la puerta a un
     * proyecto por lo que dijo un modelo es la decisión de más peso del sistema.
     * Devolver es reversible y pone a una persona de vuelta en el circuito.
     *
     * @param administradorId quien lanzó el análisis; la columna del revisor no
     *                        admite nulos y esta es la persona que lo autorizó
     * @param analisisId      de qué análisis salió, para poder revisarla
     */
    @Transactional
    public ProjectStatus decidirAutomaticamente(
            Long proyectoId, Long administradorId, Long analisisId,
            boolean aprueba, String observacion) {

        exigirAdministradorVigente(administradorId);
        return aplicar(proyectoId, administradorId,
                aprueba ? ReviewDecision.APROBADO : ReviewDecision.DEVUELTO,
                observacion, Objects.requireNonNull(analisisId, "analisisId"), null);
    }

    /**
     * Las cuatro escrituras van en una sola transacción: cambio de estado,
     * revisión, observación e historial, o ninguna.
     *
     * @param analisisId nulo si decide una persona
     */
    private ProjectStatus aplicar(
            Long proyectoId, Long administradorId, ReviewDecision decision,
            String observacion, Long analisisId, RevisionOdsSolicitada revisionOds) {

        proyectoService.bloquearParaAdministracion(proyectoId, administradorId);
        String texto = observacion == null ? "" : observacion.strip();
        exigirObservacionSiLaDecisionLoRequiere(decision, texto);

        // Quién decide sobre lo suyo se resuelve antes de mover nada. Si no está
        // autorizado, `project` corta con 403 en la línea siguiente y aquí no se
        // llega a escribir.
        boolean autorrevision = esProyectoPropio(proyectoId, administradorId);

        boolean automatica = analisisId != null;
        ValidacionDeOdsService.Alcance alcanceOds = automatica
                ? ValidacionDeOdsService.Alcance.NINGUNA
                : switch (decision) {
                    case APROBADO -> ValidacionDeOdsService.Alcance.COMPLETA;
                    case DEVUELTO -> ValidacionDeOdsService.Alcance.PARCIAL;
                    case RECHAZADO -> ValidacionDeOdsService.Alcance.NINGUNA;
                };
        ValidacionOdsPreparada validacion = validacionOds.prepararParaDecision(
                proyectoId, proyectoService.requiereDeclaracionOds(proyectoId),
                alcanceOds, revisionOds);

        ProjectStatus estado = automatica
                ? proyectoService.aplicarDecisionAutomatica(
                        proyectoId, administradorId, decision.estadoResultante())
                : proyectoService.aplicarDecision(
                        proyectoId, administradorId, decision.estadoResultante());

        ProjectReviewEntity revision = automatica
                ? ProjectReviewEntity.registrarAutomatica(
                        proyectoId, administradorId, decision, analisisId)
                : ProjectReviewEntity.registrar(proyectoId, administradorId, decision);
        ProjectReviewEntity revisionGuardada = revisionRepository.save(
                autorrevision ? revision.comoAutorrevision() : revision);
        validacionOds.registrarEnRevision(validacion, revisionGuardada.getId());

        if (!texto.isEmpty()) {
            observacionRepository.save(
                    ProjectObservationEntity.registrar(proyectoId, administradorId, texto));
            notificacionesDelUsuario.avisarAlAutor(
                    proyectoService.duenoDe(proyectoId).orElse(null),
                    TipoNotificacion.OBSERVACION_NUEVA, proyectoId);
        }
        avisarAlAutor(proyectoId, estado);
        avisarAlNivelSuperiorSiEsReversible(proyectoId, administradorId, estado);
        if (autorrevision) {
            avisarDeLaAutorrevision(proyectoId, administradorId);
        }
        return estado;
    }

    /**
     * Si quien actúa es el autor del proyecto.
     *
     * <p>Solo sirve para <em>marcar</em> y <em>avisar</em>. Quien autoriza es
     * {@code project}, que vuelve a comprobarlo por su cuenta antes de mover el
     * estado: la regla no puede depender de que este servicio se acuerde de
     * preguntar.
     */
    private boolean esProyectoPropio(Long proyectoId, Long actorId) {
        return actorId.equals(proyectoService.duenoDe(proyectoId).orElse(null));
    }

    /**
     * Una autorrevisión se avisa al resto de propietarios (2.C, audiencia
     * NIVEL_SUPERIOR).
     *
     * <p>Es el control que sustituye a la separación de funciones cuando el
     * equipo es demasiado pequeño para segregar: no se impide decidir sobre lo
     * propio, se hace imposible que pase inadvertido. La marca en la tabla lo
     * deja auditable; este aviso lo hace inmediato, que es lo que evita que se
     * descubra seis meses después.
     *
     * <p>No se avisa a quien acaba de decidir: ya lo sabe.
     */
    private void avisarDeLaAutorrevision(Long proyectoId, Long actorId) {
        List<Long> destinatarios = cuentaService.idsDeNivelSuperior().stream()
                .filter(id -> !id.equals(actorId))
                .toList();

        notificacionesDelUsuario.avisarSobreProyecto(
                destinatarios, TipoNotificacion.AUTOAPROBACION_REGISTRADA, proyectoId);
    }

    /**
     * Los propietarios del software se enteran de las decisiones que todavía
     * pueden deshacer (2.C, audiencia NIVEL_SUPERIOR).
     *
     * <p>Qué es «susceptible de reversión» no se decide aquí: lo dice
     * {@link ProjectStatus#admiteReversion()}, que es la misma fuente que usa
     * {@code revertirDecision}. Si mañana se puede revertir un estado más, el
     * aviso lo sigue solo.
     *
     * <p>No se avisa a quien acaba de decidir. Recibir una notificación de tu
     * propia acción es ruido, y el ruido es lo que hace que se dejen de leer las
     * que sí importan.
     */
    private void avisarAlNivelSuperiorSiEsReversible(
            Long proyectoId, Long actorId, ProjectStatus estado) {

        if (!estado.admiteReversion()) {
            return;
        }
        List<Long> destinatarios = cuentaService.idsDeNivelSuperior().stream()
                .filter(id -> !id.equals(actorId))
                .toList();

        notificacionesDelUsuario.avisarSobreProyecto(
                destinatarios, TipoNotificacion.DECISION_REVERSIBLE, proyectoId);
    }

    /**
     * Revierte una decisión ya tomada (bloque 1.F). Exclusiva del administrador
     * de nivel superior.
     *
     * <p>La marca se comprueba <strong>por identidad</strong>, cargando la fila
     * del actor: el {@code @PreAuthorize} del controlador solo puede exigir
     * ADMINISTRADOR, que es justo lo que también tiene un nivel superior.
     *
     * @throws DomainAccessDeniedException si el actor no lleva la marca
     */
    @Transactional
    public ProjectStatus revertirDecision(Long proyectoId, Long actorId, String motivo) {
        exigirAdministradorVigente(actorId);
        if (!cuentaService.esNivelSuperior(actorId)) {
            throw new DomainAccessDeniedException(
                    "Revertir una decisión es exclusivo del administrador de nivel superior");
        }
        String texto = motivo == null ? "" : motivo.strip();
        if (texto.isEmpty()) {
            throw new BusinessRuleViolationException(
                    "Revertir una decisión exige un motivo escrito que quede en el historial");
        }

        // De quién era la decisión que se deshace. Si no hubiera revisión previa
        // no habría nada que revertir, y la máquina de estados ya lo rechazaría.
        Long autorDeLaDecision = revisionRepository
                .findFirstByProjectIdOrderByIdDesc(proyectoId)
                .map(ProjectReviewEntity::getReviewerId)
                .orElse(actorId);

        ProjectStatus estado = proyectoService.revertirDecision(
                proyectoId, actorId, autorDeLaDecision, texto);

        // El motivo queda también como observación: es lo que el autor lee.
        observacionRepository.save(ProjectObservationEntity.registrar(
                proyectoId, actorId, "Decisión revertida. " + texto));
        avisarAlAutor(proyectoId, estado);
        return estado;
    }

    /**
     * El aviso comparte transacción con la decisión: si la decisión se deshace,
     * la notificación tampoco existió.
     *
     * <p>Son <strong>dos canales del mismo hecho</strong> y no una duplicación:
     * la fila de {@code notifications} es la cola del correo, que avisa fuera
     * del sistema, y la de {@code user_notifications} es la campana, que avisa
     * dentro. Comparten el disparador —esta línea— y nada más. El envío real
     * sigue fuera de la Fase 1 (ver {@code EnvioDeNotificaciones}).
     */
    private void avisarAlAutor(Long proyectoId, ProjectStatus estado) {
        notificacionService.registrarPendiente(
                proyectoId,
                proyectoService.correoDelDueno(proyectoId).orElse(null),
                estado.valorPersistido());

        tipoDeAviso(estado).ifPresent(tipo -> notificacionesDelUsuario.avisarAlAutor(
                proyectoService.duenoDe(proyectoId).orElse(null), tipo, proyectoId));
    }

    /** Los estados que el autor tiene que enterarse de que ocurrieron. */
    private static Optional<TipoNotificacion> tipoDeAviso(ProjectStatus estado) {
        return Optional.ofNullable(switch (estado) {
            case DEVUELTO -> TipoNotificacion.PROYECTO_DEVUELTO;
            case APROBADO -> TipoNotificacion.PROYECTO_APROBADO;
            case RECHAZADO -> TipoNotificacion.PROYECTO_RECHAZADO;
            case PUBLICADO -> TipoNotificacion.PROYECTO_PUBLICADO;
            // Tomar para revisar no se avisa: no es una decisión y llenaría la
            // campana del autor de ruido sin nada que hacer.
            default -> null;
        });
    }

    /**
     * Devolver o rechazar sin explicar qué falla deja al autor sin nada que
     * corregir, así que la observación es regla de negocio y no solo un campo
     * obligatorio del formulario: el 422 sale igual aunque nadie pase por la
     * interfaz.
     */
    private static void exigirObservacionSiLaDecisionLoRequiere(
            ReviewDecision decision, String observacion) {

        boolean exigeExplicacion =
                decision == ReviewDecision.DEVUELTO || decision == ReviewDecision.RECHAZADO;
        if (exigeExplicacion && observacion.isEmpty()) {
            throw new BusinessRuleViolationException(
                    "Una decisión de " + decision.valorPersistido()
                            + " exige una observación que explique qué debe corregir el autor");
        }
    }

    private void exigirAdministradorVigente(Long actorId) {
        if (!cuentaService.bloquearAdministradorVigente(actorId)) {
            throw new DomainAccessDeniedException(
                    "La cuenta no tiene permiso administrativo vigente");
        }
    }

}
