package com.ideario.banco.ods.api;

import com.ideario.banco.ods.service.GestionDeDeclaracionOdsService;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Contribución por ODS")
@RestController
@RequestMapping("/api/v1/proyectos/{id}/ods")
public class DeclaracionOdsController {

    private final GestionDeDeclaracionOdsService gestion;

    public DeclaracionOdsController(GestionDeDeclaracionOdsService gestion) {
        this.gestion = gestion;
    }

    @Operation(summary = "Declaración ODS vigente. Dueño o administrador.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public RespuestasDeOds.Declaracion consultar(@PathVariable Long id) {
        return RespuestasDeOds.Declaracion.de(
                gestion.consultar(id, UsuarioAutenticado.idActual()));
    }

    @Operation(summary = "Reemplaza la declaración ODS completa. Solo el dueño en estado editable.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @PutMapping
    public RespuestasDeOds.Declaracion reemplazar(
            @PathVariable Long id,
            @Valid @RequestBody SolicitudesDeOds.Reemplazo solicitud) {
        return RespuestasDeOds.Declaracion.de(gestion.reemplazar(
                id, UsuarioAutenticado.idActual(), solicitud.versionEsperada(),
                solicitud.comoDominio()));
    }
}
