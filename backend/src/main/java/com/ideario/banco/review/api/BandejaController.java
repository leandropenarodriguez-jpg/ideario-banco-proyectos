package com.ideario.banco.review.api;

import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.review.repository.FiltroDeBandeja;
import com.ideario.banco.review.service.BandejaService;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Validación")
@RestController
@RequestMapping("/api/v1/validacion")
public class BandejaController {

    /** RNF §6.3: todo listado va paginado y con tope de tamaño. */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 100;

    private final BandejaService bandejaService;

    public BandejaController(BandejaService bandejaService) {
        this.bandejaService = bandejaService;
    }

    @Operation(summary = "Cola de proyectos pendientes de decisión, lo más antiguo primero. "
            + "Administrador (todos) o profesor tutor (solo sus estudiantes asignados).")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','PROFESOR')")
    @GetMapping("/bandeja")
    public PagedModel<BandejaItemResponse> bandeja(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long facultadId,
            @RequestParam(required = false) Long grupoId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        FiltroDeBandeja filtro = new FiltroDeBandeja(
                estadoDe(estado), categoriaId, facultadId, grupoId);
        int tamano = Math.clamp(size, 1, TAMANO_MAXIMO_DE_PAGINA);
        int pagina = Math.max(page, 0);

        return new PagedModel<>(bandejaService
                .pendientes(UsuarioAutenticado.idActual(), filtro, PageRequest.of(pagina, tamano))
                .map(BandejaItemResponse::de));
    }

    /** Un estado desconocido no filtra, en vez de reventar la petición. */
    private static ProjectStatus estadoDe(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return ProjectStatus.desdeValorPersistido(valor);
        } catch (IllegalArgumentException ignorado) {
            return null;
        }
    }
}
