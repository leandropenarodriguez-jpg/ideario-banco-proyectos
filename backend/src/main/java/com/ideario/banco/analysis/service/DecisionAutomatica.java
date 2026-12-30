package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.review.service.ValidacionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aplica la decisión que sale del análisis, en modo automático.
 *
 * <p>Corre en <strong>transacción propia</strong> y no en la del análisis. Si
 * compartieran, un conflicto al decidir —un administrador que ya movió el
 * proyecto mientras el modelo trabajaba— tiraría abajo también el análisis
 * recién terminado, que sí es válido y costó dinero. Separadas, lo peor que
 * puede pasar es que el análisis quede guardado esperando a que alguien decida,
 * que es exactamente el modo manual: el fallo cae del lado seguro.
 */
@Component
public class DecisionAutomatica {

    private static final Logger LOGGER = LoggerFactory.getLogger(DecisionAutomatica.class);

    private final EvaluadorDeRubrica evaluador;
    private final ValidacionService validacionService;

    public DecisionAutomatica(EvaluadorDeRubrica evaluador, ValidacionService validacionService) {
        this.evaluador = evaluador;
        this.validacionService = validacionService;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aplicar(EncargoDeAnalisis encargo, ResultadoDelAnalisis resultado) {
        VeredictoDelAnalisis veredicto = evaluador.veredicto(resultado);

        validacionService.decidirAutomaticamente(
                encargo.proyectoId(), encargo.actorId(), encargo.analisisId(),
                veredicto.aprueba(), veredicto.motivo());

        LOGGER.info("Decisión automática aplicada al proyecto {} desde el análisis {}: {}",
                encargo.proyectoId(), encargo.analisisId(),
                veredicto.aprueba() ? "aprobado" : "devuelto");
    }
}
