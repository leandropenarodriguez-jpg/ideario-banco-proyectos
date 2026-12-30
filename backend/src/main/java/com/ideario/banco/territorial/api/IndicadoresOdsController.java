package com.ideario.banco.territorial.api;

import com.ideario.banco.territorial.domain.AgrupacionOds;
import com.ideario.banco.territorial.domain.EstadoTerritorial;
import com.ideario.banco.territorial.repository.FiltroTerritorial;
import com.ideario.banco.territorial.service.IndicadoresOdsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "Contribución validada por ODS")
@RestController
@RequestMapping("/api/v1/ods")
public class IndicadoresOdsController {

    private static final int MAXIMO_GRUPOS = 250;

    private final IndicadoresOdsService servicio;

    public IndicadoresOdsController(IndicadoresOdsService servicio) {
        this.servicio = servicio;
    }

    @Operation(summary = "Contribución validada por ODS y dimensión. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/indicadores")
    public RespuestasTerritoriales.Indicadores indicadores(
            @RequestParam(defaultValue = "municipio") AgrupacionOds agruparPor,
            @RequestParam(required = false) @Positive Long categoriaId,
            @RequestParam(required = false) EstadoTerritorial estado,
            @RequestParam(required = false) @Positive Long grupoId,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) @Positive Long departamentoId,
            @RequestParam(required = false) @Positive Long municipioId,
            @RequestParam(required = false) @Min(1) @Max(17) Short numeroOds,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "250") int size) {
        return servicio.consultar(
                agruparPor,
                new FiltroTerritorial(
                        categoriaId, estado, grupoId, ano, departamentoId, municipioId),
                numeroOds,
                Math.max(page, 0), Math.clamp(size, 1, MAXIMO_GRUPOS));
    }
}
