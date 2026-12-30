package com.ideario.banco.export.api;

import com.ideario.banco.export.repository.FiltroDeExportacion;
import com.ideario.banco.export.service.ExportacionService;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@Tag(name = "Exportación")
@RestController
public class ExportacionController {

    private final ExportacionService exportacionService;

    public ExportacionController(ExportacionService exportacionService) {
        this.exportacionService = exportacionService;
    }

    /**
     * Devuelve un {@code StreamingResponseBody} y no un {@code byte[]}: el
     * cuerpo se escribe conforme se lee de la base, así que la memoria no crece
     * con el número de proyectos.
     */
    @Operation(summary = "Exporta el listado de administración a CSV. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping("/api/v1/proyectos/exportacion")
    public ResponseEntity<StreamingResponseBody> exportar(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long grupoId,
            @RequestParam(required = false) String texto) {

        FiltroDeExportacion filtro = new FiltroDeExportacion(
                estadoDe(estado), categoriaId, grupoId, texto);
        Long administradorId = UsuarioAutenticado.idActual();
        String nombre = "ideario-proyectos-" + LocalDate.now() + ".csv";

        StreamingResponseBody cuerpo = salida -> {
            int filas = exportacionService.escribir(salida, filtro);
            exportacionService.registrar(administradorId, filtro, filas);
        };

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(cuerpo);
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
