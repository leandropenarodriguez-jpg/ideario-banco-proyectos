package com.ideario.banco.review.api;

import com.ideario.banco.review.service.ValidacionService;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Auditoría de decisiones. Va aparte de {@link ValidacionController} porque
 * aquel cuelga de {@code /proyectos/{id}} y responde «qué le pasó a este
 * proyecto»; esto recorre todos y responde «quién decidió sobre lo suyo».
 */
@Tag(name = "Auditoría de decisiones")
@RestController
@RequestMapping("/api/v1/auditoria")
public class AuditoriaDeDecisionesController {

    private final ValidacionService validacionService;

    public AuditoriaDeDecisionesController(ValidacionService validacionService) {
        this.validacionService = validacionService;
    }

    /**
     * El {@code @PreAuthorize} solo puede exigir ADMINISTRADOR —es lo que
     * demuestra el token, y un nivel superior lo es también—, así que la marca la
     * comprueba el servicio contra la fila de la cuenta.
     */
    @Operation(summary = "Decisiones tomadas sobre un proyecto propio, de todo el sistema. "
            + "Solo administrador de nivel superior.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping("/autorrevisiones")
    public List<AutorrevisionResponse> autorrevisiones(
            @RequestParam(defaultValue = "50") int limite) {

        return validacionService
                .autorrevisiones(UsuarioAutenticado.idActual(), limite)
                .stream().map(AutorrevisionResponse::de).toList();
    }
}
