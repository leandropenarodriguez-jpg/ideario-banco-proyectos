package com.ideario.banco.user.api;

import com.ideario.banco.user.service.CuentaService;
import com.ideario.banco.user.service.TutorDisponible;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Catálogo de profesores disponibles como tutores de proyecto.
 *
 * <p>Vive aparte de {@link CuentaController} para que el directorio completo de
 * cuentas siga cerrado a nivel de clase para {@code ADMINISTRADOR}. Aquí solo
 * salen nombre, institución y programa de profesores activos y aprobados: nunca
 * correos ni estados de cuenta (RN-010).
 */
@Tag(name = "Tutores")
@RestController
@RequestMapping("/api/v1/tutores")
public class TutoresController {

    private final CuentaService cuentaService;

    public TutoresController(CuentaService cuentaService) {
        this.cuentaService = cuentaService;
    }

    @Operation(summary = "Lista profesores activos y aprobados disponibles como docente a cargo. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping
    public List<TutorResponse> listar() {
        return cuentaService.profesoresVigentes().stream()
                .map(TutorResponse::de)
                .toList();
    }

    public record TutorResponse(
            Long id,
            String nombre,
            String institucion,
            String programa) {

        static TutorResponse de(TutorDisponible tutor) {
            return new TutorResponse(
                    tutor.id(),
                    tutor.nombre(),
                    tutor.institucion(),
                    tutor.programa());
        }
    }
}
