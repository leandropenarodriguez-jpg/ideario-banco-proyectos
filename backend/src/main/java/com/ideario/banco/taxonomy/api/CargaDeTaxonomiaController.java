package com.ideario.banco.taxonomy.api;

import com.ideario.banco.taxonomy.service.CargaDeTaxonomiaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Taxonomía académica · carga")
@RestController
@RequestMapping("/api/v1/taxonomia/cargas")
public class CargaDeTaxonomiaController {

    private final CargaDeTaxonomiaService cargaDeTaxonomiaService;

    public CargaDeTaxonomiaController(CargaDeTaxonomiaService cargaDeTaxonomiaService) {
        this.cargaDeTaxonomiaService = cargaDeTaxonomiaService;
    }

    @Operation(summary = "Valida la carga y devuelve el diff sin escribir nada. Solo ADMINISTRADOR.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/simulacion")
    public ResultadoDeCarga simular(@RequestBody CargaDeTaxonomia carga) {
        return cargaDeTaxonomiaService.simular(carga);
    }

    @Operation(summary = "Aplica la carga completa en una transacción. Solo ADMINISTRADOR, "
            + "con reautenticación por contraseña.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping
    public ResultadoDeCarga aplicar(@Valid @RequestBody AplicacionDeCargaRequest solicitud) {
        return cargaDeTaxonomiaService.aplicar(solicitud.carga(), solicitud.password());
    }
}
