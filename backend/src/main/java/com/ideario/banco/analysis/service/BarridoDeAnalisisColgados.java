package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.EstadoDelAnalisis;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import com.ideario.banco.analysis.repository.ProjectAnalysisRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rescata los análisis que se quedaron a medias porque el proceso murió.
 *
 * <p>Si la aplicación cae con un análisis en vuelo ({@code en_proceso} o
 * {@code pendiente} abandonado), su fila bloquearía futuros reanálisis con 409.
 * Esta tarea periódica marca esos análisis como fallidos para desbloquear el
 * proyecto.
 */
@Component
public class BarridoDeAnalisisColgados {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(BarridoDeAnalisisColgados.class);

    private final ProjectAnalysisRepository analisisRepository;
    private final Duration umbral;

    public BarridoDeAnalisisColgados(
            ProjectAnalysisRepository analisisRepository,
            @Value("${app.analisis.minutos-para-darlo-por-colgado:30}") int minutos) {
        this.analisisRepository = analisisRepository;
        this.umbral = Duration.ofMinutes(minutos);
    }

    /**
     * Cada cuarto de hora. Anotado con {@code @Transactional} en el propio punto
     * de entrada para que Spring envuelva realmente la ejecución programada
     * (evitando autoinvocación que se salte el proxy).
     */
    @Scheduled(cron = "${app.analisis.cron-barrido-colgados:0 */15 * * * *}")
    @Transactional
    public void barrer() {
        int rescatados = rescatarLosColgados(Instant.now());
        if (rescatados > 0) {
            LOGGER.warn("Se rescataron {} análisis colgados: llevaban más de {} minutos"
                            + " sin dar señales de vida y bloqueaban su proyecto.",
                    rescatados, umbral.toMinutes());
        }
    }

    /**
     * El trabajo, con el instante inyectado.
     *
     * @return cuántos análisis se rescataron
     */
    @Transactional
    public int rescatarLosColgados(Instant ahora) {
        Instant limite = ahora.minus(umbral);
        List<ProjectAnalysisEntity> colgados = new ArrayList<>(
                analisisRepository.colgadosDesdeAntesDe(EstadoDelAnalisis.EN_PROCESO, limite));
        colgados.addAll(
                analisisRepository.pendientesDesdeAntesDe(EstadoDelAnalisis.PENDIENTE, limite));

        if (colgados.isEmpty()) {
            return 0;
        }

        for (ProjectAnalysisEntity analisis : colgados) {
            analisis.fallar("El proceso que lo ejecutaba se detuvo y el análisis"
                    + " quedó a medias. Se puede volver a lanzar.");
        }
        analisisRepository.saveAll(colgados);
        return colgados.size();
    }
}
