package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.FaseDelAnalisis;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import com.ideario.banco.analysis.repository.ProjectAnalysisRepository;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persiste las transiciones y el avance del análisis en transacciones cortas.
 *
 * <p><strong>Es un bean aparte a propósito.</strong> {@code EjecutorDelAnalisis}
 * coordina descarga de adjuntos, extracción y llamadas HTTP al proveedor fuera
 * de toda transacción para no retener conexiones de HikariCP durante minutos.
 * Cada cambio de estado o progreso pasa por aquí y se confirma de inmediato para
 * que las consultas concurrentes, el canal SSE y el barrido de colgados vean el
 * estado real.
 */
@Component
public class EscritorDeProgreso {

    private static final Logger LOGGER = LoggerFactory.getLogger(EscritorDeProgreso.class);

    private final ProjectAnalysisRepository analisisRepository;

    public EscritorDeProgreso(ProjectAnalysisRepository analisisRepository) {
        this.analisisRepository = analisisRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean iniciar(Long analisisId) {
        Optional<ProjectAnalysisEntity> encontrado = analisisRepository.findById(analisisId);
        if (encontrado.isEmpty()) {
            return false;
        }
        encontrado.get().empezar();
        return true;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void anotarFase(Long analisisId, FaseDelAnalisis fase, int total) {
        analisisRepository.findById(analisisId).ifPresent(analisis -> {
            try {
                analisis.avanzarFase(fase, total);
            } catch (RuntimeException noSePudo) {
                // Lo típico es que el análisis ya terminara mientras se anotaba.
                // No es motivo para nada más que un apunte.
                LOGGER.debug("No se pudo anotar la fase {} del análisis {}: {}",
                        fase, analisisId, noSePudo.getMessage());
            }
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void anotarProgreso(Long analisisId, int hechas) {
        analisisRepository.findById(analisisId).ifPresent(analisis -> {
            try {
                analisis.registrarProgreso(hechas);
            } catch (RuntimeException noSePudo) {
                LOGGER.debug("No se pudo anotar el progreso {} del análisis {}: {}",
                        hechas, analisisId, noSePudo.getMessage());
            }
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void completar(
            Long analisisId,
            String resultadoJson,
            String modelo,
            String versionDelPrompt,
            int unidadesEntrada,
            int unidadesSalida,
            long duracionMs) {
        analisisRepository.findById(analisisId).ifPresent(analisis -> analisis.completar(
                resultadoJson, modelo, versionDelPrompt, unidadesEntrada, unidadesSalida, duracionMs));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void fallar(Long analisisId, String motivo) {
        analisisRepository.findById(analisisId).ifPresent(analisis -> analisis.fallar(motivo));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<ProjectAnalysisEntity> leerInstantanea(Long analisisId) {
        return analisisRepository.findById(analisisId);
    }
}
