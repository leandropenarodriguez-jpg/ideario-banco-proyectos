package com.ideario.banco.dashboard.api;

import com.ideario.banco.dashboard.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Panel del administrador")
@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "Indicadores y actividad del panel (RF-024). Solo ADMINISTRADOR.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping("/resumen")
    public ResumenDashboardResponse resumen() {
        return dashboardService.resumen();
    }
}
