package com.ideario.banco.notification.api;

import com.ideario.banco.notification.repository.BandejaDeNotificaciones.FilaDeNotificacion;
import com.ideario.banco.notification.service.NotificacionesDelUsuarioService;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Avisos del usuario en curso.
 *
 * <p>Ninguna ruta admite un identificador de destinatario: quién pregunta sale
 * del token y nada más. Pedir el ajeno no es que esté prohibido, es que no se
 * puede expresar.
 */
@Tag(name = "Notificaciones")
@RestController
@RequestMapping("/api/v1/notificaciones")
@PreAuthorize("isAuthenticated()")
public class NotificacionController {

    /** RNF §6.3: todo listado va paginado y con tope de tamaño. */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 50;

    private final NotificacionesDelUsuarioService notificaciones;

    public NotificacionController(NotificacionesDelUsuarioService notificaciones) {
        this.notificaciones = notificaciones;
    }

    @Operation(summary = "Notificaciones propias, las más recientes primero, "
            + "con el conteo de no leídas. Cualquier rol autenticado.")
    @GetMapping
    public BandejaDeNotificacionesResponse listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Long destinatarioId = UsuarioAutenticado.idActual();
        int tamano = Math.clamp(size, 1, TAMANO_MAXIMO_DE_PAGINA);
        Page<FilaDeNotificacion> pagina = notificaciones.listar(
                destinatarioId, PageRequest.of(Math.max(page, 0), tamano));

        return new BandejaDeNotificacionesResponse(
                pagina.map(NotificacionResponse::de).getContent(),
                new PagedModel<>(pagina).getMetadata(),
                notificaciones.noLeidas(destinatarioId));
    }

    @Operation(summary = "Elimina una notificación propia. Una ajena responde 404.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        notificaciones.eliminar(id, UsuarioAutenticado.idActual());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Elimina todas las notificaciones propias del usuario autenticado.")
    @DeleteMapping
    public ResponseEntity<Void> eliminarTodas() {
        notificaciones.eliminarTodas(UsuarioAutenticado.idActual());
        return ResponseEntity.noContent().build();
    }
    @Operation(summary = "Marca una notificación propia como leída. Una ajena responde 404.")
    @PostMapping("/{id}/lectura")
    public ResponseEntity<Void> marcarLeida(@PathVariable Long id) {
        notificaciones.marcarLeida(id, UsuarioAutenticado.idActual());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Marca como leídas todas las propias.")
    @PostMapping("/lectura")
    public ResponseEntity<Void> marcarTodasLeidas() {
        notificaciones.marcarTodasLeidas(UsuarioAutenticado.idActual());
        return ResponseEntity.noContent().build();
    }
}
