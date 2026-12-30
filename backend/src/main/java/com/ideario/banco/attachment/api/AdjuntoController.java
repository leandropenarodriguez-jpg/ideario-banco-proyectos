package com.ideario.banco.attachment.api;

import com.ideario.banco.attachment.service.AdjuntoDescargable;
import com.ideario.banco.attachment.service.AdjuntoService;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Documentos adjuntos. La subida y el borrado son del dueño; la lectura, del
 * dueño o del administrador. Un adjunto de un proyecto ajeno responde 404 por la
 * misma razón que el proyecto: un 403 confirmaría que existe.
 */
@Tag(name = "Adjuntos")
@RestController
public class AdjuntoController {

    private final AdjuntoService adjuntoService;

    public AdjuntoController(AdjuntoService adjuntoService) {
        this.adjuntoService = adjuntoService;
    }

    @Operation(summary = "Sube un adjunto. Solo el dueño y solo en borrador o devuelto.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @PostMapping("/api/v1/proyectos/{id}/adjuntos")
    public ResponseEntity<AdjuntoResponse> subir(
            @PathVariable Long id, @RequestParam("archivo") MultipartFile archivo) {
        AdjuntoResponse creado = AdjuntoResponse.de(
                adjuntoService.subir(id, UsuarioAutenticado.idActual(), archivo));
        return ResponseEntity
                .created(URI.create("/api/v1/adjuntos/" + creado.id() + "/contenido"))
                .body(creado);
    }

    @Operation(summary = "Adjuntos vigentes del proyecto. Dueño o administrador.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/api/v1/proyectos/{id}/adjuntos")
    public List<AdjuntoResponse> listar(@PathVariable Long id) {
        return adjuntoService.listar(id, UsuarioAutenticado.idActual())
                .stream().map(AdjuntoResponse::de).toList();
    }

    /**
     * Descarga por streaming autenticado. Siempre {@code attachment}: servir
     * {@code inline} un archivo subido por un usuario haría que el navegador lo
     * interprete en el origen de Ideario.
     */
    @Operation(summary = "Descarga el contenido del adjunto. Dueño o administrador.")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/api/v1/adjuntos/{id}/contenido")
    public ResponseEntity<InputStreamResource> contenido(@PathVariable Long id) {
        AdjuntoDescargable adjunto = adjuntoService.descargar(id, UsuarioAutenticado.idActual());

        ContentDisposition disposicion = ContentDisposition.attachment()
                .filename(adjunto.nombreDescarga(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(adjunto.contentType()))
                .contentLength(adjunto.tamano())
                .body(new InputStreamResource(adjunto.contenido()));
    }

    @Operation(summary = "Elimina lógicamente un adjunto. Solo el dueño.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @DeleteMapping("/api/v1/adjuntos/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        adjuntoService.eliminar(id, UsuarioAutenticado.idActual());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Decide si un adjunto será público. Solo el dueño y mientras sea editable.")
    @PreAuthorize("hasAnyRole('ESTUDIANTE','PROFESOR','ADMINISTRADOR')")
    @PatchMapping("/api/v1/adjuntos/{id}/visibilidad")
    public AdjuntoResponse cambiarVisibilidad(
            @PathVariable Long id,
            @jakarta.validation.Valid @RequestBody VisibilidadAdjuntoRequest solicitud) {
        return AdjuntoResponse.de(adjuntoService.cambiarVisibilidad(
                id, UsuarioAutenticado.idActual(), solicitud.publico()));
    }
}
