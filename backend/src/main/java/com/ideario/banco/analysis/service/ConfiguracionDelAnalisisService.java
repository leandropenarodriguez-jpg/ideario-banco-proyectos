package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.AnalysisSettingsEntity;
import com.ideario.banco.analysis.domain.ModoDeAnalisis;
import com.ideario.banco.analysis.repository.AnalysisSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Modo de análisis vigente y su cambio.
 *
 * <p>El modo de una facultad anula el global. Si una facultad no dice nada,
 * hereda; y si no hay ni global —base recién creada, algo raro—, se cae a
 * {@code MANUAL}: ante la duda, no decide la máquina.
 */
@Service
public class ConfiguracionDelAnalisisService {

    private final AnalysisSettingsRepository settingsRepository;

    public ConfiguracionDelAnalisisService(AnalysisSettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    @Transactional(readOnly = true)
    public ModoDeAnalisis modoGlobal() {
        return settingsRepository.findByFacultyIdIsNull()
                .map(AnalysisSettingsEntity::getMode)
                .orElse(ModoDeAnalisis.MANUAL);
    }

    /**
     * @param facultadId nulo si el proyecto no cuelga de ninguna facultad, en
     *                   cuyo caso manda el global
     */
    @Transactional(readOnly = true)
    public ModoDeAnalisis modoPara(Long facultadId) {
        if (facultadId == null) {
            return modoGlobal();
        }
        return settingsRepository.findByFacultyId(facultadId)
                .map(AnalysisSettingsEntity::getMode)
                .orElseGet(this::modoGlobal);
    }

    @Transactional
    public ModoDeAnalisis cambiarModoGlobal(ModoDeAnalisis modo, Long actorId) {
        AnalysisSettingsEntity ajuste = settingsRepository.findByFacultyIdIsNull()
                .orElseGet(() -> settingsRepository.save(
                        AnalysisSettingsEntity.global(ModoDeAnalisis.MANUAL, actorId)));
        ajuste.cambiarA(modo, actorId);
        return modo;
    }

    @Transactional
    public ModoDeAnalisis cambiarModoDeFacultad(
            Long facultadId, ModoDeAnalisis modo, Long actorId) {

        AnalysisSettingsEntity ajuste = settingsRepository.findByFacultyId(facultadId)
                .orElseGet(() -> settingsRepository.save(
                        AnalysisSettingsEntity.paraFacultad(facultadId, modo, actorId)));
        ajuste.cambiarA(modo, actorId);
        return modo;
    }

    /** Quitar la anulación devuelve la facultad al modo global. */
    @Transactional
    public void quitarAnulacionDeFacultad(Long facultadId) {
        settingsRepository.findByFacultyId(facultadId).ifPresent(settingsRepository::delete);
    }
}
