package com.ideario.banco.ods.service;

import com.ideario.banco.ods.domain.ProjectSdgContributionEntity;
import com.ideario.banco.ods.domain.ProjectSdgDeclarationEntity;
import com.ideario.banco.ods.domain.ProjectSdgValidationResultEntity;
import com.ideario.banco.ods.domain.ResultadoDeValidacionOds;
import com.ideario.banco.ods.domain.SustainableDevelopmentGoalEntity;
import com.ideario.banco.ods.repository.ProjectSdgContributionRepository;
import com.ideario.banco.ods.repository.ProjectSdgDeclarationRepository;
import com.ideario.banco.ods.repository.ProjectSdgValidationEventRepository;
import com.ideario.banco.ods.repository.ProjectSdgValidationResultRepository;
import com.ideario.banco.ods.repository.SustainableDevelopmentGoalRepository;
import com.ideario.banco.project.service.DeclaracionOdsDelProyecto;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lecturas ODS y puerta escalar que consume el ciclo de envío del proyecto. */
@Service
public class ConsultaDeOdsService implements DeclaracionOdsDelProyecto {

    private final SustainableDevelopmentGoalRepository goalRepository;
    private final ProjectSdgDeclarationRepository declarationRepository;
    private final ProjectSdgContributionRepository contributionRepository;
    private final ProjectSdgValidationEventRepository validationEventRepository;
    private final ProjectSdgValidationResultRepository validationResultRepository;

    public ConsultaDeOdsService(
            SustainableDevelopmentGoalRepository goalRepository,
            ProjectSdgDeclarationRepository declarationRepository,
            ProjectSdgContributionRepository contributionRepository,
            ProjectSdgValidationEventRepository validationEventRepository,
            ProjectSdgValidationResultRepository validationResultRepository) {
        this.goalRepository = goalRepository;
        this.declarationRepository = declarationRepository;
        this.contributionRepository = contributionRepository;
        this.validationEventRepository = validationEventRepository;
        this.validationResultRepository = validationResultRepository;
    }

    @Transactional(readOnly = true)
    public List<OdsDelCatalogo> catalogo() {
        return goalRepository.findAllByOrderByNumberAsc().stream()
                .map(ods -> new OdsDelCatalogo(ods.getNumber(), ods.getNameEs(), ods.getColorHex()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existeDeclaracionVigente(Long proyectoId) {
        return declarationRepository.findByProjectIdAndSupersededAtIsNull(proyectoId).isPresent();
    }

    @Transactional(readOnly = true)
    public VistaDeDeclaracionOds vista(Long proyectoId, boolean requiereDeclaracion) {
        return declarationRepository.findByProjectIdAndSupersededAtIsNull(proyectoId)
                .map(declaracion -> vista(declaracion, requiereDeclaracion))
                .orElseGet(() -> new VistaDeDeclaracionOds(
                        null, null, requiereDeclaracion, null, null,
                        EstadoDeValidacionOds.SIN_DECLARACION,
                        null, null, null, null, List.of()));
    }

    @Transactional(readOnly = true)
    public boolean declaracionVigenteEstaValidada(Long proyectoId) {
        return declarationRepository.findByProjectIdAndSupersededAtIsNull(proyectoId)
                .map(declaracion -> vista(declaracion, true).estadoValidacion()
                        == EstadoDeValidacionOds.VALIDADA)
                .orElse(false);
    }

    private VistaDeDeclaracionOds vista(
            ProjectSdgDeclarationEntity declaracion, boolean requiereDeclaracion) {
        List<ProjectSdgContributionEntity> contribuciones = contributionRepository
                .findByDeclarationIdOrderByPrimaryContributionDescIdAsc(declaracion.getId());
        Map<Short, SustainableDevelopmentGoalEntity> catalogo = goalRepository.findAllById(
                        contribuciones.stream().map(ProjectSdgContributionEntity::getSdgNumber).toList())
                .stream().collect(Collectors.toMap(SustainableDevelopmentGoalEntity::getNumber, Function.identity()));

        var evento = validationEventRepository.eventoAplicable(declaracion.getId());
        Map<Long, ProjectSdgValidationResultEntity> resultados = evento
                .map(fila -> validationResultRepository.findByValidationEventId(fila.getEventoId()).stream()
                        .collect(Collectors.toMap(
                                ProjectSdgValidationResultEntity::getContributionId,
                                Function.identity())))
                .orElseGet(Map::of);

        List<VistaDeDeclaracionOds.Contribucion> filas = contribuciones.stream().map(contribucion -> {
            SustainableDevelopmentGoalEntity ods = catalogo.get(contribucion.getSdgNumber());
            if (ods == null) {
                throw new IllegalStateException(
                        "La contribución señala un ODS inexistente: " + contribucion.getSdgNumber());
            }
            ProjectSdgValidationResultEntity resultado = resultados.get(contribucion.getId());
            return new VistaDeDeclaracionOds.Contribucion(
                    contribucion.getId(), contribucion.getSdgNumber(), ods.getNameEs(), ods.getColorHex(),
                    contribucion.isPrimaryContribution(), contribucion.getContribution(),
                    contribucion.isAutomated(), contribucion.getAnalysisId(),
                    estadoDe(resultado), resultado == null ? null : resultado.getObservation());
        }).toList();

        EstadoDeValidacionOds estado = estadoGlobal(filas);
        return new VistaDeDeclaracionOds(
                declaracion.getId(), declaracion.getVersion(), requiereDeclaracion,
                declaracion.getDeclaredBy(), declaracion.getCreatedAt(), estado,
                evento.map(fila -> fila.getActorId()).orElse(null),
                evento.map(fila -> fila.getActorNombre()).orElse(null),
                evento.map(fila -> fila.getFecha()).orElse(null),
                evento.map(fila -> fila.getVia()).orElse(null), filas);
    }

    private static EstadoDeValidacionOds estadoDe(ProjectSdgValidationResultEntity resultado) {
        if (resultado == null) {
            return EstadoDeValidacionOds.SIN_VALIDAR;
        }
        return resultado.getResult() == ResultadoDeValidacionOds.VALIDADA
                ? EstadoDeValidacionOds.VALIDADA : EstadoDeValidacionOds.OBJETADA;
    }

    private static EstadoDeValidacionOds estadoGlobal(
            List<VistaDeDeclaracionOds.Contribucion> contribuciones) {
        if (contribuciones.stream().anyMatch(
                fila -> fila.estadoValidacion() == EstadoDeValidacionOds.OBJETADA)) {
            return EstadoDeValidacionOds.OBJETADA;
        }
        if (!contribuciones.isEmpty() && contribuciones.stream().allMatch(
                fila -> fila.estadoValidacion() == EstadoDeValidacionOds.VALIDADA)) {
            return EstadoDeValidacionOds.VALIDADA;
        }
        return EstadoDeValidacionOds.SIN_VALIDAR;
    }

    public record OdsDelCatalogo(short numero, String nombre, String color) {
    }
}
