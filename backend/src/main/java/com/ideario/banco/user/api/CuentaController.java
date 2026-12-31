package com.ideario.banco.user.api;

import com.ideario.banco.shared.security.UsuarioAutenticado;
import com.ideario.banco.user.api.SolicitudesDeCuenta.CambioDeRol;
import com.ideario.banco.user.api.SolicitudesDeCuenta.CambioDeSuspension;
import com.ideario.banco.user.api.SolicitudesDeCuenta.ResolucionDeCuenta;
import com.ideario.banco.user.service.GestionDeCuentasService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operaciones sobre cuentas.
 *
 * <p><strong>No hay ninguna ruta que otorgue o retire la marca de nivel
 * superior</strong>, ni siquiera protegida. Es la decisión central del bloque:
 * si existiera, esa ruta sería el objetivo de cualquier ataque contra el
 * sistema. La marca se concede solo desde un script ejecutado por quien tiene
 * acceso al servidor, de modo que escalar exige comprometer el servidor y no
 * una sesión.
 *
 * <p>El {@code @PreAuthorize} exige ADMINISTRADOR, que es lo que el token puede
 * demostrar. Que además lleve la marca lo comprueba el servicio contra la fila
 * de la cuenta: el rol de un nivel superior es ADMINISTRADOR como el de
 * cualquier otro, así que la autoridad del token no basta.
 */
@Tag(name = "Cuentas")
@RestController
@RequestMapping("/api/v1/cuentas")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class CuentaController {

    /** RNF §6.3: todo listado va paginado y con tope de tamaño. */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 100;

    private final GestionDeCuentasService gestionDeCuentasService;

    public CuentaController(GestionDeCuentasService gestionDeCuentasService) {
        this.gestionDeCuentasService = gestionDeCuentasService;
    }

    /**
     * Resuelve una cuenta pendiente. Basta con ser administrador: es trabajo
     * corriente de administración y no toca los privilegios de nadie, a
     * diferencia del resto de operaciones de este controlador.
     */
    @Operation(summary = "Aprueba o rechaza una cuenta pendiente. Administrador.")
    @PostMapping("/{id}/aprobacion")
    public CuentaResponse resolver(
            @PathVariable Long id, @Valid @RequestBody ResolucionDeCuenta solicitud) {

        return CuentaResponse.de(gestionDeCuentasService.resolverCuenta(
                UsuarioAutenticado.idActual(), id, solicitud.aprobar()));
    }

    private static Pageable paginacion(int page, int size) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), TAMANO_MAXIMO_DE_PAGINA));
    }

    /** Un filtro vacío es «sin filtro», no una búsqueda de la cadena vacía. */
    private static String normalizar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }

    /**
     * Directorio de cuentas. El {@code @PreAuthorize} exige ADMINISTRADOR; que
     * además lleve la marca lo comprueba el servicio. Un administrador normal
     * recibe 403 aunque llegue hasta aquí.
     */
    @Operation(summary = "Lista cuentas con filtros. Solo administrador de nivel superior.")
    @GetMapping
    public PagedModel<CuentaDeDirectorioResponse> listar(
            @RequestParam(required = false) String rol,
            @RequestParam(required = false) String estadoCuenta,
            @RequestParam(required = false) String suspension,
            @RequestParam(required = false) String texto,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        return new PagedModel<>(gestionDeCuentasService
                .listar(UsuarioAutenticado.idActual(), normalizar(rol), normalizar(estadoCuenta),
                        normalizar(suspension), texto, paginacion(page, size))
                .map(CuentaDeDirectorioResponse::de));
    }

    @Operation(summary = "Cambia el rol de una cuenta. Solo administrador de nivel superior.")
    @PatchMapping("/{id}/rol")
    public CuentaResponse cambiarRol(
            @PathVariable Long id, @Valid @RequestBody CambioDeRol solicitud) {
        return CuentaResponse.de(gestionDeCuentasService.cambiarRol(
                UsuarioAutenticado.idActual(), id, solicitud.rol().comoRoleName()));
    }

    @Operation(summary = "Suspende o restituye una cuenta. Solo administrador de nivel superior.")
    @PatchMapping("/{id}/suspension")
    public CuentaResponse cambiarSuspension(
            @PathVariable Long id, @Valid @RequestBody CambioDeSuspension solicitud) {
        return CuentaResponse.de(gestionDeCuentasService.cambiarSuspension(
                UsuarioAutenticado.idActual(), id,
                solicitud.grado().comoSuspension(), solicitud.motivo()));
    }

    @Operation(summary = "Registra y aprueba directamente a un docente de la Universidad del Magdalena. Solo administrador de nivel superior.")
    @PostMapping("/docentes")
    public CuentaResponse registrarDocente(
            @Valid @RequestBody SolicitudesDeCuenta.RegistroDeDocente solicitud) {
        return CuentaResponse.de(gestionDeCuentasService.registrarDocente(
                UsuarioAutenticado.idActual(),
                solicitud.nombre(),
                solicitud.correo(),
                solicitud.password(),
                solicitud.programa()));
    }
}
