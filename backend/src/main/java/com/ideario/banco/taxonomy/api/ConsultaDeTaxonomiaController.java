package com.ideario.banco.taxonomy.api;

import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.taxonomy.service.ConsultaDeTaxonomiaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consulta de la taxonomía. Por defecto solo activos; `incluirInactivos` es
 * exclusivo del administrador porque revela estructura administrativa que el
 * resto de roles no necesita.
 */
@Tag(name = "Taxonomía académica · consulta")
@RestController
@RequestMapping("/api/v1/taxonomia")
public class ConsultaDeTaxonomiaController {

    /** RNF §6.3: todo listado va paginado y con tope de tamaño. */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 100;

    private final ConsultaDeTaxonomiaService consultaDeTaxonomiaService;

    public ConsultaDeTaxonomiaController(ConsultaDeTaxonomiaService consultaDeTaxonomiaService) {
        this.consultaDeTaxonomiaService = consultaDeTaxonomiaService;
    }

    @Operation(summary = "Universidades. Cualquier rol autenticado.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/universidades")
    public PagedModel<UniversidadResponse> universidades(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        verificarAccesoAInactivos(incluirInactivos);
        return new PagedModel<>(consultaDeTaxonomiaService
                .universidades(incluirInactivos, paginacion(page, size, Sort.by("name", "id")))
                .map(UniversidadResponse::de));
    }

    @Operation(summary = "Facultades de una universidad. Cualquier rol autenticado.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/universidades/{id}/facultades")
    public PagedModel<FacultadResponse> facultades(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        verificarAccesoAInactivos(incluirInactivos);
        return new PagedModel<>(consultaDeTaxonomiaService
                .facultadesDe(id, incluirInactivos, paginacion(page, size, Sort.by("name", "id")))
                .map(FacultadResponse::de));
    }

    @Operation(summary = "Asignaturas de una facultad. Cualquier rol autenticado.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/facultades/{id}/asignaturas")
    public PagedModel<AsignaturaResponse> asignaturas(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        verificarAccesoAInactivos(incluirInactivos);
        return new PagedModel<>(consultaDeTaxonomiaService
                .asignaturasDe(id, incluirInactivos, paginacion(page, size, Sort.by("name", "id")))
                .map(AsignaturaResponse::de));
    }

    @Operation(summary = "Grupos de una asignatura. Cualquier rol autenticado.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/asignaturas/{id}/grupos")
    public PagedModel<GrupoResponse> grupos(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        verificarAccesoAInactivos(incluirInactivos);
        return new PagedModel<>(consultaDeTaxonomiaService
                .gruposDe(id, incluirInactivos, paginacion(page, size, Sort.by("code", "term", "id")))
                .map(GrupoResponse::de));
    }

    @Operation(summary = "Árbol completo para el explorador en cascada. Cualquier rol autenticado.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/arbol")
    public ArbolDeTaxonomia arbol(
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        verificarAccesoAInactivos(incluirInactivos);
        return consultaDeTaxonomiaService.arbol(incluirInactivos);
    }

    private static Pageable paginacion(int page, int size, Sort orden) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), TAMANO_MAXIMO_DE_PAGINA),
                orden);
    }

    private static void verificarAccesoAInactivos(boolean incluirInactivos) {
        if (incluirInactivos && !esAdministrador()) {
            throw new DomainAccessDeniedException(
                    "Solo el administrador puede consultar elementos inactivos");
        }
    }

    private static boolean esAdministrador() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        return autenticacion != null && autenticacion.getAuthorities().stream()
                .anyMatch(autoridad -> "ROLE_ADMINISTRADOR".equals(autoridad.getAuthority()));
    }
}
