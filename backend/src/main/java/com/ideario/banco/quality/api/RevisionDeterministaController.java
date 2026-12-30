package com.ideario.banco.quality.api;

import com.ideario.banco.quality.service.RevisionDeterministaService;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Revisión determinista")
@RestController
@RequestMapping("/api/v1/proyectos")
public class RevisionDeterministaController {

    private final RevisionDeterministaService revisiones;

    public RevisionDeterministaController(RevisionDeterministaService revisiones) {
        this.revisiones = revisiones;
    }

    @Operation(
            summary = "Revisa la ficha sin IA ni persistencia",
            description = "Ejecuta las comprobaciones deterministas disponibles sobre el proyecto "
                    + "para su dueño o un administrador vigente. Un proyecto ajeno se presenta como inexistente.")
    @ApiResponse(responseCode = "200", description = "Fotografía revisada")
    @ApiResponse(responseCode = "401", description = "Autenticación requerida")
    @ApiResponse(responseCode = "404", description = "Proyecto inexistente o ajeno")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}/revision")
    public RevisionDeterministaResponse revisar(@PathVariable Long id) {
        return RevisionDeterministaResponse.de(
                revisiones.revisar(id, UsuarioAutenticado.idActual()));
    }
}
