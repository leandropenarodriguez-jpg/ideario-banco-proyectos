package com.ideario.banco.analysis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.domain.EstadoDelAnalisis;
import com.ideario.banco.analysis.domain.ModoDeAnalisis;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.repository.ProjectAnalysisRepository;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.shared.error.StateConflictException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Lanza, consulta y edita análisis de proyectos.
 *
 * <p>El análisis es lento —extraer, trocear y llamar al modelo por bloque—, así
 * que el lanzamiento <strong>no espera</strong>: encola, responde y el estado se
 * consulta después. Bloquear un hilo de petición durante un minuto agota el
 * servidor con una docena de análisis simultáneos.
 */
@Service
public class AnalisisDeProyectoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AnalisisDeProyectoService.class);

    private final ProjectAnalysisRepository analisisRepository;
    private final ConfiguracionDelAnalisisService configuracion;
    private final ObjectMapper objectMapper;
    private final EjecutorDelAnalisis ejecutor;
    private final ProyectoService proyectos;

    public AnalisisDeProyectoService(
            ProjectAnalysisRepository analisisRepository,
            ConfiguracionDelAnalisisService configuracion,
            ObjectMapper objectMapper,
            EjecutorDelAnalisis ejecutor,
            ProyectoService proyectos) {
        this.analisisRepository = analisisRepository;
        this.configuracion = configuracion;
        this.objectMapper = objectMapper;
        this.ejecutor = ejecutor;
        this.proyectos = proyectos;
    }

    /**
     * Encola un análisis y devuelve su identificador. La ejecución ocurre
     * después, fuera del hilo de la petición.
     *
     * @throws BusinessRuleViolationException si el modo es manual: no es un
     *                                        error, es que la IA está apagada a
     *                                        propósito y hay que decirlo así
     */
    @Transactional
    public Long lanzar(Long proyectoId, Long facultadId, Long actorId) {
        ModoDeAnalisis modo = configuracion.modoPara(facultadId);
        if (!modo.usaLaIa()) {
            throw new BusinessRuleViolationException(
                    "El análisis por IA está en modo manual para este proyecto");
        }

        // Un análisis anterior queda descartado, no borrado: el histórico de qué
        // dijo el modelo antes es lo que permite comparar versiones.
        analisisRepository.findFirstByProjectIdOrderByIdDesc(proyectoId)
                .filter(anterior -> !anterior.getStatus().haTerminado())
                .ifPresent(enCurso -> {
                    throw new StateConflictException(
                            "Ya hay un análisis en curso para este proyecto");
                });

        proyectos.duenoDe(proyectoId)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));

        ProjectAnalysisEntity analisis = analisisRepository.save(
                ProjectAnalysisEntity.encolar(proyectoId));

        ejecutarTrasConfirmar(new EncargoDeAnalisis(
                analisis.getId(), proyectoId, actorId, modo.decideLaMaquina()));
        return analisis.getId();
    }

    /**
     * Encola la ejecución para cuando la transacción en curso se confirme.
     *
     * <p>Si se lanzara dentro, un rollback dejaría un análisis corriendo sobre
     * una fila que nunca llegó a existir, y su resultado se guardaría contra un
     * identificador huérfano.
     *
     * <p>La llamada va al bean del ejecutor y no a un método de esta clase:
     * {@code @Async} y {@code @Transactional} viven en su proxy, y una llamada
     * interna se los saltaría en silencio. El síntoma sería un análisis que se
     * queda para siempre en «pendiente», porque nada de lo que hiciera llegaría
     * a guardarse.
     */
    private void ejecutarTrasConfirmar(EncargoDeAnalisis encargo) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            ejecutor.ejecutar(encargo);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                ejecutor.ejecutar(encargo);
            }
        });
    }

    @Transactional(readOnly = true)
    public ProjectAnalysisEntity vigenteDe(Long proyectoId) {
        return analisisRepository.findFirstByProjectIdOrderByIdDesc(proyectoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Este proyecto todavía no tiene análisis"));
    }

    /**
     * Guarda la edición del administrador junto al original.
     *
     * <p>Solo tiene sentido sobre un análisis completado: editar uno fallido
     * sería redactar a mano lo que la máquina no llegó a decir, y presentarlo
     * como una corrección de su trabajo.
     */
    @Transactional
    public ProjectAnalysisEntity editar(
            Long analisisId, ResultadoDelAnalisis edicion, Long administradorId) {

        ProjectAnalysisEntity analisis = analisisRepository.findById(analisisId)
                .orElseThrow(() -> new ResourceNotFoundException("El análisis no existe"));

        if (analisis.getStatus() != EstadoDelAnalisis.COMPLETADO) {
            throw new StateConflictException(
                    "Solo se puede editar un análisis completado");
        }
        analisis.editar(comoJson(edicion), administradorId);
        return analisis;
    }

    /** Lo que se muestra: la edición si existe, y si no el original. */
    public Optional<String> resultadoVigenteDe(ProjectAnalysisEntity analisis) {
        return Optional.ofNullable(
                analisis.estaEditado() ? analisis.getEditedJson() : analisis.getResultJson());
    }

    private String comoJson(ResultadoDelAnalisis resultado) {
        try {
            return objectMapper.writeValueAsString(resultado);
        } catch (JsonProcessingException fallo) {
            LOGGER.error("No se pudo serializar el resultado del análisis");
            throw new IllegalStateException("El resultado del análisis no se pudo guardar");
        }
    }
}
