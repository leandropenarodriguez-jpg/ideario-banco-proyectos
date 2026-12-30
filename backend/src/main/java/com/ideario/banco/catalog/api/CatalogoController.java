package com.ideario.banco.catalog.api;

import com.ideario.banco.catalog.api.RespuestasDeCatalogo.CategoriaResponse;
import com.ideario.banco.catalog.api.RespuestasDeCatalogo.TipoProyectoResponse;
import com.ideario.banco.catalog.api.SolicitudesDeCatalogo.CambioDeEstado;
import com.ideario.banco.catalog.api.SolicitudesDeCatalogo.CambioDeNombre;
import com.ideario.banco.catalog.api.SolicitudesDeCatalogo.NuevaCategoria;
import com.ideario.banco.catalog.api.SolicitudesDeCatalogo.NuevoTipo;
import com.ideario.banco.catalog.service.CatalogoService;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Catálogos de clasificación (RF-012).
 *
 * <p>Consultar es de cualquier rol autenticado —el autor los necesita para
 * llenar la ficha—, pero ver los inactivos es exclusivo del administrador:
 * revela estructura administrativa que nadie más necesita.
 */
@Tag(name = "Catálogos")
@RestController
@RequestMapping("/api/v1/catalogos")
public class CatalogoController {

    /** RNF §6.3: todo listado va paginado y con tope de tamaño. */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 100;

    private final CatalogoService catalogoService;

    public CatalogoController(CatalogoService catalogoService) {
        this.catalogoService = catalogoService;
    }

    @Operation(summary = "Categorías activas. Cualquier rol autenticado.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/categorias")
    public PagedModel<CategoriaResponse> categorias(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        verificarAccesoAInactivos(incluirInactivos);
        return new PagedModel<>(catalogoService
                .categorias(incluirInactivos, paginacion(page, size))
                .map(CategoriaResponse::de));
    }

    @Operation(summary = "Tipos de proyecto activos. Cualquier rol autenticado.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/tipos-proyecto")
    public PagedModel<TipoProyectoResponse> tipos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean incluirInactivos) {
        verificarAccesoAInactivos(incluirInactivos);
        return new PagedModel<>(catalogoService
                .tiposDeProyecto(incluirInactivos, paginacion(page, size))
                .map(TipoProyectoResponse::de));
    }

    @Operation(summary = "Crea una categoría. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/categorias")
    public ResponseEntity<CategoriaResponse> crearCategoria(
            @Valid @RequestBody NuevaCategoria solicitud) {
        CategoriaResponse creada = CategoriaResponse.de(
                catalogoService.crearCategoria(solicitud.nombre(), solicitud.clave()));
        return ResponseEntity
                .created(URI.create("/api/v1/catalogos/categorias/" + creada.id()))
                .body(creada);
    }

    @Operation(summary = "Crea un tipo de proyecto. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/tipos-proyecto")
    public ResponseEntity<TipoProyectoResponse> crearTipo(@Valid @RequestBody NuevoTipo solicitud) {
        TipoProyectoResponse creado = TipoProyectoResponse.de(
                catalogoService.crearTipo(solicitud.nombre()));
        return ResponseEntity
                .created(URI.create("/api/v1/catalogos/tipos-proyecto/" + creado.id()))
                .body(creado);
    }

    @Operation(summary = "Renombra una categoría. La clave no cambia. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PatchMapping("/categorias/{id}")
    public CategoriaResponse renombrarCategoria(
            @PathVariable Long id, @Valid @RequestBody CambioDeNombre solicitud) {
        return CategoriaResponse.de(catalogoService.renombrarCategoria(id, solicitud.nombre()));
    }

    @Operation(summary = "Renombra un tipo de proyecto. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PatchMapping("/tipos-proyecto/{id}")
    public TipoProyectoResponse renombrarTipo(
            @PathVariable Long id, @Valid @RequestBody CambioDeNombre solicitud) {
        return TipoProyectoResponse.de(catalogoService.renombrarTipo(id, solicitud.nombre()));
    }

    @Operation(summary = "Activa o desactiva una categoría. Nunca se borra. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PatchMapping("/categorias/{id}/estado")
    public CategoriaResponse cambiarEstadoDeCategoria(
            @PathVariable Long id, @Valid @RequestBody CambioDeEstado solicitud) {
        return CategoriaResponse.de(
                catalogoService.cambiarEstadoDeCategoria(id, solicitud.activa()));
    }

    @Operation(summary = "Activa o desactiva un tipo de proyecto. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PatchMapping("/tipos-proyecto/{id}/estado")
    public TipoProyectoResponse cambiarEstadoDeTipo(
            @PathVariable Long id, @Valid @RequestBody CambioDeEstado solicitud) {
        return TipoProyectoResponse.de(catalogoService.cambiarEstadoDeTipo(id, solicitud.activa()));
    }

    private static Pageable paginacion(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), TAMANO_MAXIMO_DE_PAGINA),
                Sort.by("name", "id"));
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
