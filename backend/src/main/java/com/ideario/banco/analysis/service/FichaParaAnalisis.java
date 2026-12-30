package com.ideario.banco.analysis.service;

import com.ideario.banco.project.service.ProyectoService;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Trae la ficha de un proyecto en la forma que el análisis necesita.
 *
 * <p>Vive aquí y no en {@code project} porque es una vista del análisis sobre la
 * ficha, no parte del ciclo del proyecto. Y pide los campos por su nombre de
 * contrato, no por el de la base, para que un hallazgo pueda citar
 * `metodologia` y la interfaz lleve al usuario a ese control.
 */
@Component
public class FichaParaAnalisis {

    private final ProyectoService proyectoService;

    public FichaParaAnalisis(ProyectoService proyectoService) {
        this.proyectoService = proyectoService;
    }

    @Transactional(readOnly = true)
    public Map<String, String> de(Long proyectoId) {
        return proyectoService.fichaParaAnalisis(proyectoId);
    }
}
