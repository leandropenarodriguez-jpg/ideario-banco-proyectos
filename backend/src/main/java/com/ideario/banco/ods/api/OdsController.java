package com.ideario.banco.ods.api;

import com.ideario.banco.ods.service.ConsultaDeOdsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Objetivos de Desarrollo Sostenible")
@RestController
@RequestMapping("/api/v1/ods")
public class OdsController {

    private final ConsultaDeOdsService consulta;

    public OdsController(ConsultaDeOdsService consulta) {
        this.consulta = consulta;
    }

    /** Catálogo oficial cerrado: siempre son exactamente diecisiete filas. */
    @Operation(summary = "Catálogo oficial de los 17 ODS. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping
    public List<RespuestasDeOds.Ods> catalogo() {
        return consulta.catalogo().stream().map(RespuestasDeOds.Ods::de).toList();
    }
}
