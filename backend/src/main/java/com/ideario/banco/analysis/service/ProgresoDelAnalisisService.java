package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.api.EmisoresDeProgreso;
import com.ideario.banco.analysis.api.RespuestasDeAnalisis.AnalisisResponse;
import com.ideario.banco.analysis.domain.FaseDelAnalisis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Entrega el {@link ProgresoDeAnalisis} de un análisis y avisa a quien mire.
 *
 * <p>Toda escritura y lectura de instantánea delega en {@link EscritorDeProgreso}
 * (bean separado con {@code REQUIRES_NEW}) para que los avances queden
 * confirmados en PostgreSQL antes de emitirse por SSE y nunca dependan de una
 * transacción larga ni de autoinvocaciones internas.
 */
@Service
public class ProgresoDelAnalisisService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ProgresoDelAnalisisService.class);

    private final EscritorDeProgreso escritor;
    private final EmisoresDeProgreso emisores;

    public ProgresoDelAnalisisService(
            EscritorDeProgreso escritor,
            EmisoresDeProgreso emisores) {
        this.escritor = escritor;
        this.emisores = emisores;
    }

    /**
     * Un {@link ProgresoDeAnalisis} atado a un análisis concreto.
     *
     * <p>Se entrega así, y no con el identificador en cada llamada, para que el
     * orquestador no tenga que arrastrarlo: él sabe de bloques, no de filas.
     */
    public ProgresoDeAnalisis para(Long analisisId) {
        return new ProgresoDeAnalisis() {
            @Override
            public void fase(FaseDelAnalisis fase, int total) {
                escritor.anotarFase(analisisId, fase, total);
                avisarAQuienMire(analisisId);
            }

            @Override
            public void avanzar(int hechas) {
                escritor.anotarProgreso(analisisId, hechas);
                avisarAQuienMire(analisisId);
            }
        };
    }

    /**
     * Empuja el estado ya confirmado a quien esté escuchando.
     */
    public void avisarAQuienMire(Long analisisId) {
        if (emisores.cuantosEscuchan(analisisId) == 0) {
            return;
        }
        try {
            escritor.leerInstantanea(analisisId).ifPresent(
                    analisis -> emisores.avisar(analisisId, AnalisisResponse.de(analisis)));
        } catch (RuntimeException noSePudo) {
            LOGGER.debug("No se pudo avisar del progreso del análisis {}: {}",
                    analisisId, noSePudo.getMessage());
        }
    }

    /**
     * Emite la instantánea final (completado o fallido) y cierra los emisores SSE
     * para no dejar conexiones abiertas hasta el timeout de 30 minutos.
     */
    public void notificarYCerrar(Long analisisId) {
        try {
            avisarAQuienMire(analisisId);
        } finally {
            emisores.cerrar(analisisId);
        }
    }
}
