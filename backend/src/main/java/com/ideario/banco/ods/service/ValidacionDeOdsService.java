package com.ideario.banco.ods.service;

import com.ideario.banco.ods.domain.ProjectSdgContributionEntity;
import com.ideario.banco.ods.domain.ProjectSdgValidationEventEntity;
import com.ideario.banco.ods.domain.ProjectSdgValidationResultEntity;
import com.ideario.banco.ods.domain.ResultadoDeValidacionOds;
import com.ideario.banco.ods.repository.ProjectSdgContributionRepository;
import com.ideario.banco.ods.repository.ProjectSdgDeclarationRepository;
import com.ideario.banco.ods.repository.ProjectSdgValidationEventRepository;
import com.ideario.banco.ods.repository.ProjectSdgValidationResultRepository;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.StateConflictException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Valida una versión sin crear un circuito alterno al de revisión/publicación. */
@Service
public class ValidacionDeOdsService {

    public enum Alcance {
        COMPLETA,
        PARCIAL,
        NINGUNA
    }

    private final ProjectSdgDeclarationRepository declarationRepository;
    private final ProjectSdgContributionRepository contributionRepository;
    private final ProjectSdgValidationEventRepository eventRepository;
    private final ProjectSdgValidationResultRepository resultRepository;
    private final ConsultaDeOdsService consulta;

    public ValidacionDeOdsService(
            ProjectSdgDeclarationRepository declarationRepository,
            ProjectSdgContributionRepository contributionRepository,
            ProjectSdgValidationEventRepository eventRepository,
            ProjectSdgValidationResultRepository resultRepository,
            ConsultaDeOdsService consulta) {
        this.declarationRepository = declarationRepository;
        this.contributionRepository = contributionRepository;
        this.eventRepository = eventRepository;
        this.resultRepository = resultRepository;
        this.consulta = consulta;
    }

    @Transactional(readOnly = true)
    public ValidacionOdsPreparada prepararParaDecision(
            Long proyectoId, boolean declaracionObligatoria, Alcance alcance,
            RevisionOdsSolicitada solicitud) {
        if (alcance == Alcance.NINGUNA) {
            if (solicitud != null) {
                throw new BusinessRuleViolationException(
                        "Esta decisión no admite una revisión ODS");
            }
            return ValidacionOdsPreparada.ninguna();
        }
        return preparar(
                proyectoId, declaracionObligatoria, alcance == Alcance.COMPLETA, solicitud);
    }

    /**
     * Una publicación reutiliza una validación humana completa si ya existe. Si
     * la aprobación fue automática, la versión sigue sin validar y la propia
     * publicación exige el cuerpo humano.
     */
    @Transactional(readOnly = true)
    public ValidacionOdsPreparada prepararParaPublicacion(
            Long proyectoId, boolean declaracionObligatoria,
            RevisionOdsSolicitada solicitud) {
        if (consulta.declaracionVigenteEstaValidada(proyectoId)) {
            if (solicitud != null) {
                throw new BusinessRuleViolationException(
                        "La declaración ODS ya fue validada en la aprobación vigente");
            }
            return ValidacionOdsPreparada.ninguna();
        }
        return preparar(proyectoId, declaracionObligatoria, true, solicitud);
    }

    @Transactional
    public void registrarEnRevision(ValidacionOdsPreparada preparada, Long revisionId) {
        if (!preparada.existe()) {
            return;
        }
        ProjectSdgValidationEventEntity evento = eventRepository.save(
                ProjectSdgValidationEventEntity.duranteRevision(
                        preparada.declaracionId(), preparada.proyectoId(), revisionId));
        guardarResultados(evento.getId(), preparada.declaracionId(), preparada.resultados());
    }

    @Transactional
    public void registrarEnPublicacion(ValidacionOdsPreparada preparada, Long historialId) {
        if (!preparada.existe()) {
            return;
        }
        ProjectSdgValidationEventEntity evento = eventRepository.save(
                ProjectSdgValidationEventEntity.durantePublicacion(
                        preparada.declaracionId(), preparada.proyectoId(), historialId));
        guardarResultados(evento.getId(), preparada.declaracionId(), preparada.resultados());
    }

    private ValidacionOdsPreparada preparar(
            Long proyectoId, boolean declaracionObligatoria,
            boolean completa, RevisionOdsSolicitada solicitud) {
        var declaracion = declarationRepository.findByProjectIdAndSupersededAtIsNull(proyectoId);
        if (declaracion.isEmpty()) {
            if (declaracionObligatoria) {
                throw new BusinessRuleViolationException(
                        "El proyecto exige una declaración ODS vigente");
            }
            if (solicitud != null) {
                throw new StateConflictException("El proyecto no tiene una declaración ODS vigente");
            }
            return ValidacionOdsPreparada.ninguna();
        }
        if (solicitud == null) {
            if (completa) {
                throw new BusinessRuleViolationException(
                        "La aprobación o publicación exige validar la declaración ODS");
            }
            return ValidacionOdsPreparada.ninguna();
        }
        if (!declaracion.get().getId().equals(solicitud.declaracionId())) {
            throw new StateConflictException(
                    "La declaración ODS enviada ya no es la versión vigente");
        }

        List<ProjectSdgContributionEntity> contribuciones = contributionRepository
                .findByDeclarationIdOrderByPrimaryContributionDescIdAsc(declaracion.get().getId());
        Map<Long, ProjectSdgContributionEntity> porId = contribuciones.stream()
                .collect(Collectors.toMap(ProjectSdgContributionEntity::getId, Function.identity()));
        Set<Long> repetidos = new HashSet<>();
        List<ValidacionOdsPreparada.Resultado> resultados = solicitud.resultados().stream()
                .map(resultado -> prepararResultado(resultado, porId, repetidos))
                .toList();

        if (resultados.isEmpty()) {
            throw new BusinessRuleViolationException(
                    "Una revisión ODS debe incluir al menos una contribución");
        }
        if (completa && (resultados.size() != contribuciones.size()
                || resultados.stream().anyMatch(
                        resultado -> resultado.resultado() != ResultadoDeValidacionOds.VALIDADA))) {
            throw new BusinessRuleViolationException(
                    "La aprobación o publicación exige validar todas las contribuciones ODS");
        }
        return new ValidacionOdsPreparada(
                proyectoId, declaracion.get().getId(), resultados);
    }

    private static ValidacionOdsPreparada.Resultado prepararResultado(
            RevisionOdsSolicitada.Resultado solicitado,
            Map<Long, ProjectSdgContributionEntity> contribuciones,
            Set<Long> ids) {
        if (solicitado == null || solicitado.contribucionId() == null
                || solicitado.resultado() == null) {
            throw new BusinessRuleViolationException(
                    "Cada resultado ODS exige contribución y decisión");
        }
        if (!ids.add(solicitado.contribucionId())) {
            throw new BusinessRuleViolationException(
                    "Una contribución ODS no se puede validar dos veces en la misma revisión");
        }
        if (!contribuciones.containsKey(solicitado.contribucionId())) {
            throw new StateConflictException(
                    "La contribución ODS no pertenece a la declaración vigente");
        }
        String observacion = solicitado.observacion() == null
                || solicitado.observacion().isBlank() ? null : solicitado.observacion().strip();
        if (observacion != null && observacion.length() > 2000) {
            throw new BusinessRuleViolationException(
                    "La observación ODS admite hasta 2000 caracteres");
        }
        if (solicitado.resultado() == ResultadoDeValidacionOds.OBJETADA
                && observacion == null) {
            throw new BusinessRuleViolationException(
                    "Una contribución ODS objetada exige una observación");
        }
        return new ValidacionOdsPreparada.Resultado(
                solicitado.contribucionId(), solicitado.resultado(), observacion);
    }

    private void guardarResultados(
            Long eventoId, Long declaracionId,
            List<ValidacionOdsPreparada.Resultado> resultados) {
        resultRepository.saveAll(resultados.stream()
                .map(resultado -> ProjectSdgValidationResultEntity.registrar(
                        eventoId, resultado.contribucionId(),
                        declaracionId,
                        resultado.resultado(),
                        resultado.observacion()))
                .toList());
    }
}
