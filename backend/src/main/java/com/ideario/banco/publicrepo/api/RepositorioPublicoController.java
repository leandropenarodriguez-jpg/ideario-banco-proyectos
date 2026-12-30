package com.ideario.banco.publicrepo.api;

import com.ideario.banco.attachment.service.AdjuntoDescargable;
import com.ideario.banco.publicrepo.repository.FiltroPublico;
import com.ideario.banco.publicrepo.repository.OrdenPublico;
import com.ideario.banco.publicrepo.service.RepositorioPublicoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Repositorio público. <strong>Todo lo que hay aquí lo lee cualquiera.</strong>
 *
 * <p>No lleva {@code @PreAuthorize}: las tres rutas están declaradas una a una
 * en la lista blanca de la cadena de seguridad. Que estén ahí y no bajo un
 * comodín es deliberado — con {@code /publico/**} abierto, cualquier ruta futura
 * mal ubicada quedaría pública sin que nadie lo decidiera.
 */
@Tag(name = "Repositorio público")
@RestController
@RequestMapping("/api/v1/publico")
public class RepositorioPublicoController {

    /**
     * Tope estricto: sin sesión no hay nada que encarezca el raspado salvo el
     * tamaño de página y el control de tasa.
     */
    private static final int TAMANO_MAXIMO_DE_PAGINA = 50;

    private final RepositorioPublicoService servicio;

    public RepositorioPublicoController(RepositorioPublicoService servicio) {
        this.servicio = servicio;
    }

    @Operation(summary = "Proyectos publicados con consentimiento. Público.")
    @GetMapping("/proyectos")
    public PagedModel<RespuestasPublicas.Fila> proyectos(
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long tipoId,
            @RequestParam(required = false) Short ano,
            @RequestParam(required = false) Long departamentoId,
            @RequestParam(required = false) Long municipioId,
            @RequestParam(required = false) Long facultadId,
            @RequestParam(required = false) Long universidadId,
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) String orden,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        FiltroPublico filtro = new FiltroPublico(
                categoriaId, tipoId, ano, departamentoId, municipioId,
                facultadId, universidadId, texto);
        int tamano = Math.clamp(size, 1, TAMANO_MAXIMO_DE_PAGINA);
        int pagina = Math.max(page, 0);

        return new PagedModel<>(servicio
                .listar(filtro, OrdenPublico.desdeClave(orden), PageRequest.of(pagina, tamano))
                .map(RespuestasPublicas.Fila::de));
    }

    @Operation(summary = "Opciones de los filtros, solo con lo que hay publicado. Público.")
    @GetMapping("/filtros")
    public java.util.Map<String, java.util.List<RespuestasPublicas.Opcion>> filtros() {
        return servicio.filtros().entrySet().stream().collect(java.util.stream.Collectors.toMap(
                java.util.Map.Entry::getKey,
                entrada -> entrada.getValue().stream().map(RespuestasPublicas.Opcion::de).toList()));
    }

    @Operation(summary = "Ficha de un proyecto publicado, por su código. Público.")
    @GetMapping("/proyectos/{codigo}")
    public RespuestasPublicas.Ficha proyecto(@PathVariable String codigo) {
        return RespuestasPublicas.Ficha.de(servicio.porCodigo(codigo));
    }

    /**
     * Siempre {@code attachment}, nunca {@code inline}: servir en línea un
     * archivo subido por un usuario lo haría interpretarse en el origen de
     * Ideario, y aquí el visitante ni siquiera se ha identificado.
     */
    @Operation(summary = "Descarga un documento marcado como público. Público.")
    @GetMapping("/adjuntos/{id}/contenido")
    public ResponseEntity<InputStreamResource> contenido(@PathVariable Long id) {
        AdjuntoDescargable adjunto = servicio.descargar(id);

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
}
