package com.ideario.banco.ods.service;

import com.ideario.banco.ods.domain.DeclaracionOds;
import com.ideario.banco.ods.domain.ProjectSdgContributionEntity;
import com.ideario.banco.ods.domain.ProjectSdgDeclarationEntity;
import com.ideario.banco.ods.repository.ProjectSdgContributionRepository;
import com.ideario.banco.ods.repository.ProjectSdgDeclarationRepository;
import com.ideario.banco.ods.repository.SustainableDevelopmentGoalRepository;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.shared.error.StateConflictException;
import com.ideario.banco.user.service.CuentaAutenticable;
import com.ideario.banco.user.service.CuentaService;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta y reemplazo completo de la declaración por su propietario. */
@Service
public class GestionDeDeclaracionOdsService {

    private final ProyectoService proyectoService;
    private final CuentaService cuentaService;
    private final ConsultaDeOdsService consulta;
    private final SustainableDevelopmentGoalRepository goalRepository;
    private final ProjectSdgDeclarationRepository declarationRepository;
    private final ProjectSdgContributionRepository contributionRepository;

    public GestionDeDeclaracionOdsService(
            ProyectoService proyectoService,
            CuentaService cuentaService,
            ConsultaDeOdsService consulta,
            SustainableDevelopmentGoalRepository goalRepository,
            ProjectSdgDeclarationRepository declarationRepository,
            ProjectSdgContributionRepository contributionRepository) {
        this.proyectoService = proyectoService;
        this.cuentaService = cuentaService;
        this.consulta = consulta;
        this.goalRepository = goalRepository;
        this.declarationRepository = declarationRepository;
        this.contributionRepository = contributionRepository;
    }

    @Transactional
    public VistaDeDeclaracionOds consultar(Long proyectoId, Long actorId) {
        cuentaVigente(actorId);
        proyectoService.exigirAcceso(proyectoId, actorId);
        return consulta.vista(proyectoId, proyectoService.requiereDeclaracionOds(proyectoId));
    }

    @Transactional
    public VistaDeDeclaracionOds reemplazar(
            Long proyectoId, Long autorId, Integer versionEsperada,
            List<DeclaracionOds.Contribucion> contribuciones) {
        cuentaVigente(autorId);
        proyectoService.bloquearParaEdicion(proyectoId, autorId);

        final DeclaracionOds declaracion;
        try {
            declaracion = new DeclaracionOds(contribuciones);
        } catch (IllegalArgumentException invalida) {
            throw new BusinessRuleViolationException(invalida.getMessage());
        }
        exigirCatalogoCompleto(declaracion);

        var vigente = declarationRepository.bloquearVigente(proyectoId);
        Integer versionActual = vigente.map(ProjectSdgDeclarationEntity::getVersion).orElse(null);
        // Un cliente puede perder la respuesta y repetir la petición con la
        // versión anterior. Si el estado deseado ya es el vigente, responderlo
        // es idempotencia; crear otra versión o devolver 409 sería castigar el
        // reintento de una operación que sí terminó.
        if (vigente.isPresent() && tieneElMismoContenido(vigente.get().getId(), declaracion)) {
            return consulta.vista(proyectoId, proyectoService.requiereDeclaracionOds(proyectoId));
        }
        if (!java.util.Objects.equals(versionEsperada, versionActual)) {
            throw new StateConflictException(
                    "La declaración ODS cambió; vuelve a cargar la versión vigente");
        }

        vigente.ifPresent(anterior -> {
            anterior.reemplazar();
            declarationRepository.saveAndFlush(anterior);
        });

        if (declaracion.contribuciones().isEmpty()) {
            return consulta.vista(proyectoId, false);
        }

        try {
            ProjectSdgDeclarationEntity nueva = declarationRepository.save(
                    ProjectSdgDeclarationEntity.crear(
                            proyectoId, versionActual == null ? 1 : versionActual + 1, autorId));
            List<ProjectSdgContributionEntity> filas = declaracion.contribuciones().stream()
                    .map(contribucion -> ProjectSdgContributionEntity.declarar(
                            nueva.getId(), contribucion))
                    .toList();
            contributionRepository.saveAll(filas);
            contributionRepository.flush();
        } catch (DataIntegrityViolationException concurrencia) {
            throw new StateConflictException(
                    "La declaración ODS fue reemplazada por otra petición; vuelve a cargarla");
        }

        return consulta.vista(proyectoId, proyectoService.requiereDeclaracionOds(proyectoId));
    }

    private CuentaAutenticable cuentaVigente(Long actorId) {
        return cuentaService.buscarPorId(actorId)
                .filter(CuentaAutenticable::puedeAutenticarse)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "La cuenta no tiene acceso a declaraciones ODS"));
    }

    private void exigirCatalogoCompleto(DeclaracionOds declaracion) {
        List<Short> numeros = declaracion.contribuciones().stream()
                .map(DeclaracionOds.Contribucion::numeroOds).toList();
        if (goalRepository.findAllById(numeros).size() != numeros.size()) {
            throw new BusinessRuleViolationException("La declaración contiene un ODS inexistente");
        }
    }

    private boolean tieneElMismoContenido(Long declaracionId, DeclaracionOds declaracion) {
        var existentes = contributionRepository
                .findByDeclarationIdOrderByPrimaryContributionDescIdAsc(declaracionId);
        if (existentes.size() != declaracion.contribuciones().size()) {
            return false;
        }
        var solicitadas = declaracion.contribuciones().stream().collect(java.util.stream.Collectors.toMap(
                DeclaracionOds.Contribucion::numeroOds, java.util.function.Function.identity()));
        return existentes.stream().allMatch(existente -> {
            DeclaracionOds.Contribucion solicitada = solicitadas.get(existente.getSdgNumber());
            return solicitada != null
                    && solicitada.principal() == existente.isPrimaryContribution()
                    && solicitada.contribucion().equals(existente.getContribution());
        });
    }
}
