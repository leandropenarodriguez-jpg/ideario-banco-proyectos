package com.ideario.banco.geo.api;

import com.ideario.banco.geo.service.TerritorioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * El territorio en tres niveles para los filtros de zona.
 *
 * <p>Sin paginar, y es deliberado: el árbol se pide una vez y se despliega
 * entero en el acordeón. Paginarlo obligaría a ir a la red cada vez que alguien
 * abre una región, que es justo lo que un acordeón no debe hacer.
 */
@Tag(name = "Geografía")
@RestController
@RequestMapping("/api/v1/geo")
public class TerritorioController {

    private final TerritorioService territorioService;

    public TerritorioController(TerritorioService territorioService) {
        this.territorioService = territorioService;
    }

    /** Público por el mismo motivo que los municipios: es división oficial DANE. */
    @Operation(summary = "Regiones con sus departamentos y municipios. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/territorio")
    public ArbolTerritorialResponse territorio() {
        return territorioService.arbol();
    }
}
