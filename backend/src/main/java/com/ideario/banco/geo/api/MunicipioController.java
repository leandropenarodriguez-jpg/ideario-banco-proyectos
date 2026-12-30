package com.ideario.banco.geo.api;

import com.ideario.banco.geo.service.MunicipioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Catálogo geográfico. Alimenta los selectores de municipio de los formularios;
 * los datos provienen de la división oficial del DANE y son de solo lectura.
 */
@Tag(name = "Geografía")
@RestController
@RequestMapping("/api/v1/geo")
public class MunicipioController {

    /** RNF §6.3: todo listado va paginado y con tope de tamaño. */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 200;

    private final MunicipioService municipioService;

    public MunicipioController(MunicipioService municipioService) {
        this.municipioService = municipioService;
    }

    /**
     * Público: el registro de autores lo necesita antes de que exista sesión.
     * Son códigos DANE, dato oficial y público, sin nada personal.
     */
    @Operation(summary = "Municipios para selectores. Público.")
    @PreAuthorize("permitAll()")
    @GetMapping("/municipios")
    public PagedModel<MunicipioResponse> municipios(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        int tamano = Math.clamp(size, 1, TAMANO_MAXIMO_DE_PAGINA);
        int pagina = Math.max(page, 0);
        return new PagedModel<>(municipioService
                .listar(PageRequest.of(pagina, tamano, Sort.by("name", "id")))
                .map(MunicipioResponse::de));
    }
}
