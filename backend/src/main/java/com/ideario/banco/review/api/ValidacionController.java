package com.ideario.banco.review.api;

import com.ideario.banco.ods.api.SolicitudesDeOds;
import com.ideario.banco.ods.domain.ResultadoDeValidacionOds;
import com.ideario.banco.ods.service.RevisionOdsSolicitada;
import com.ideario.banco.review.api.SolicitudesDeValidacion.DecisionRequest;
import com.ideario.banco.review.api.SolicitudesDeValidacion.ObservacionRequest;
import com.ideario.banco.review.api.SolicitudesDeValidacion.PublicacionRequest;
import com.ideario.banco.review.api.SolicitudesDeValidacion.ReversionRequest;
import com.ideario.banco.review.domain.ReviewDecision;
import com.ideario.banco.review.service.ValidacionService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Validación")
@RestController
@RequestMapping("/api/v1/proyectos/{id}")
public class ValidacionController {

    private final ValidacionService validacionService;

    public ValidacionController(ValidacionService validacionService) {
        this.validacionService = validacionService;
    }

    @Operation(summary = "Toma el proyecto para revisarlo. Administrador o profesor tutor asignado.")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','PROFESOR')")
    @PostMapping("/revision")
    public EstadoDelProyectoResponse tomarParaRevision(@PathVariable Long id) {
        return EstadoDelProyectoResponse.de(
                id, validacionService.tomarParaRevision(id, UsuarioAutenticado.idActual()));
    }

    @Operation(summary = "Aprueba, rechaza o devuelve el proyecto en una sola operación. "
            + "Devolver y rechazar exigen observación. Administrador o profesor tutor asignado.")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','PROFESOR')")
    @PostMapping("/decision")
    public EstadoDelProyectoResponse decidir(
            @PathVariable Long id, @Valid @RequestBody DecisionRequest solicitud) {

        return EstadoDelProyectoResponse.de(id, validacionService.decidir(
                id, UsuarioAutenticado.idActual(),
                decisionDe(solicitud.decision()), solicitud.observacion(),
                revisionDe(solicitud.revisionOds()), rubricaDe(solicitud.rubrica())));
    }

    private static ValidacionService.RubricaDeEvaluacion rubricaDe(
            SolicitudesDeValidacion.Rubrica rubrica) {
        if (rubrica == null) {
            return null;
        }
        return new ValidacionService.RubricaDeEvaluacion(
                comoCorto(rubrica.pertinencia()),
                comoCorto(rubrica.metodologia()),
                comoCorto(rubrica.evidencia()),
                comoCorto(rubrica.documentacion()));
    }

    private static Short comoCorto(Integer valor) {
        return valor == null ? null : valor.shortValue();
    }

    /**
     * Deshace una decisión ya tomada: el proyecto vuelve a la bandeja marcado
     * como reexaminado. El {@code @PreAuthorize} solo puede exigir ADMINISTRADOR
     * —es lo que el token demuestra, y un nivel superior lo es también—, así que
     * la marca la comprueba el servicio contra la fila de la cuenta.
     */
    @Operation(summary = "Revierte una decisión. Solo administrador de nivel superior.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/reversion")
    public EstadoDelProyectoResponse revertir(
            @PathVariable Long id, @Valid @RequestBody ReversionRequest solicitud) {

        return EstadoDelProyectoResponse.de(id, validacionService.revertirDecision(
                id, UsuarioAutenticado.idActual(), solicitud.motivo()));
    }

    @Operation(summary = "Publica el proyecto. Exige estado aprobado y consentimiento del autor "
            + "(RN-006). Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/publicacion")
    public EstadoDelProyectoResponse publicar(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) PublicacionRequest solicitud) {
        return EstadoDelProyectoResponse.de(
                id, validacionService.publicar(
                        id, UsuarioAutenticado.idActual(),
                        revisionDe(solicitud == null ? null : solicitud.revisionOds())));
    }

    @Operation(summary = "Retira la publicación y devuelve el proyecto a aprobado. "
            + "No borra el consentimiento. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @DeleteMapping("/publicacion")
    public EstadoDelProyectoResponse retirarPublicacion(@PathVariable Long id) {
        return EstadoDelProyectoResponse.de(
                id, validacionService.retirarPublicacion(id, UsuarioAutenticado.idActual()));
    }

    @Operation(summary = "Registra una observación sin decidir. Administrador o profesor tutor asignado.")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','PROFESOR')")
    @PostMapping("/observaciones")
    public ResponseEntity<ObservacionResponse> observar(
            @PathVariable Long id, @Valid @RequestBody ObservacionRequest solicitud) {

        ObservacionResponse creada = ObservacionResponse.de(validacionService.observar(
                id, UsuarioAutenticado.idActual(), solicitud.contenido()));
        return ResponseEntity
                .created(URI.create("/api/v1/proyectos/" + id + "/observaciones"))
                .body(creada);
    }

    @Operation(summary = "Observaciones del proyecto, en orden. Dueño, profesor tutor o administrador.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/observaciones")
    public List<ObservacionResponse> observaciones(@PathVariable Long id) {
        return validacionService
                .observaciones(id, UsuarioAutenticado.idActual())
                .stream().map(ObservacionResponse::de).toList();
    }

    @Operation(summary = "Historial de estados del proyecto, en orden. Dueño, profesor tutor o administrador.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/historial")
    public List<HistorialResponse> historial(@PathVariable Long id) {
        return validacionService
                .historial(id, UsuarioAutenticado.idActual())
                .stream().map(HistorialResponse::de).toList();
    }

    private static ReviewDecision decisionDe(String valor) {
        try {
            return ReviewDecision.desdeValorPersistido(valor);
        } catch (IllegalArgumentException noReconocida) {
            throw new BusinessRuleViolationException(
                    "La decisión debe ser aprobado, rechazado o devuelto");
        }
    }

    private static RevisionOdsSolicitada revisionDe(SolicitudesDeOds.Revision solicitud) {
        if (solicitud == null) {
            return null;
        }
        return new RevisionOdsSolicitada(
                solicitud.declaracionId(),
                solicitud.resultados().stream().map(resultado -> new RevisionOdsSolicitada.Resultado(
                        resultado.contribucionId(), resultadoDeOds(resultado.resultado()),
                        resultado.observacion())).toList());
    }

    private static ResultadoDeValidacionOds resultadoDeOds(String valor) {
        try {
            return ResultadoDeValidacionOds.desdeValorPersistido(valor);
        } catch (IllegalArgumentException noReconocido) {
            throw new BusinessRuleViolationException(
                    "El resultado ODS debe ser validada u objetada");
        }
    }
}
