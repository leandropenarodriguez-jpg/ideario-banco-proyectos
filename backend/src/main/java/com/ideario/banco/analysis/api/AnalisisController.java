package com.ideario.banco.analysis.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.api.RespuestasDeAnalisis.AnalisisResponse;
import com.ideario.banco.analysis.api.RespuestasDeAnalisis.LanzamientoResponse;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.service.AnalisisDeProyectoService;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "Análisis")
@RestController
public class AnalisisController {

    /**
     * Media hora. Un análisis grande cabe de sobra —tardan entre siete y diez
     * minutos— y no deja conexiones colgadas un día entero si el cliente se fue
     * sin cerrar.
     */
    private static final long TIMEOUT_DEL_EMISOR_MS = 30L * 60L * 1000L;

    private final AnalisisDeProyectoService analisisService;
    private final ProyectoService proyectoService;
    private final ObjectMapper objectMapper;
    private final EmisoresDeProgreso emisores;

    public AnalisisController(
            AnalisisDeProyectoService analisisService,
            ProyectoService proyectoService,
            ObjectMapper objectMapper,
            EmisoresDeProgreso emisores) {
        this.analisisService = analisisService;
        this.proyectoService = proyectoService;
        this.objectMapper = objectMapper;
        this.emisores = emisores;
    }

    /**
     * Devuelve <strong>202</strong> y no 200: el análisis no ha ocurrido
     * todavía. Un 200 con el resultado obligaría a bloquear el hilo durante un
     * minuto, y una docena de análisis simultáneos dejarían el servidor sin
     * capacidad de atender a nadie.
     */
    @Operation(summary = "Lanza el análisis del proyecto. Asíncrono. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PostMapping("/api/v1/proyectos/{id}/analisis")
    public ResponseEntity<LanzamientoResponse> lanzar(@PathVariable Long id) {
        Long analisisId = analisisService.lanzar(
                id, proyectoService.facultadDe(id).orElse(null), UsuarioAutenticado.idActual());

        return ResponseEntity.accepted()
                .body(new LanzamientoResponse(String.valueOf(analisisId), "pendiente"));
    }

    @Operation(summary = "Análisis vigente del proyecto y su estado. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping("/api/v1/proyectos/{id}/analisis")
    public AnalisisResponse consultar(@PathVariable Long id) {
        return AnalisisResponse.de(analisisService.vigenteDe(id));
    }

    /**
     * El progreso en vivo, para no tener que preguntar cada segundo.
     *
     * <p><strong>Es un atajo, no la fuente de verdad.</strong> El progreso se
     * guarda igual aunque no haya nadie escuchando, y quien prefiera consultar
     * sigue viendo lo mismo en {@link #consultar}. Por eso una caída de esto no
     * rompe nada.
     *
     * <p>La comprobación del proyecto va <strong>antes</strong> de abrir el
     * emisor: si es ajeno, {@code vigenteDe} responde 404 —nunca 403, que
     * confirmaría que existe— y no llega a establecerse ninguna conexión.
     *
     * <p>El timeout es largo a propósito. Un análisis tarda entre siete y diez
     * minutos, así que media hora deja margen para uno grande sin dejar
     * conexiones colgadas un día entero; al expirar, el cliente reconecta o
     * vuelve al endpoint de consulta.
     */
    @Operation(summary = "Progreso en vivo del análisis. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping(path = "/api/v1/proyectos/{id}/analisis/eventos",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter eventos(@PathVariable Long id) {
        ProjectAnalysisEntity analisis = analisisService.vigenteDe(id);
        if (analisis.getStatus().haTerminado()) {
            SseEmitter emisorFinal = new SseEmitter(TIMEOUT_DEL_EMISOR_MS);
            try {
                emisorFinal.send(SseEmitter.event().name("progreso").data(AnalisisResponse.de(analisis)));
                emisorFinal.complete();
            } catch (IOException seFue) {
                emisorFinal.completeWithError(seFue);
            }
            return emisorFinal;
        }

        SseEmitter emisor = emisores.registrar(analisis.getId(), TIMEOUT_DEL_EMISOR_MS);
        // El estado actual se manda de entrada: quien se conecta a mitad de un
        // análisis tiene que ver por dónde va sin esperar al siguiente avance.
        try {
            emisor.send(SseEmitter.event().name("progreso").data(AnalisisResponse.de(analisis)));
        } catch (IOException seFue) {
            emisor.completeWithError(seFue);
        }
        return emisor;
    }

    /**
     * Guarda la edición junto al original, que queda recuperable. Es lo que
     * permite comparar qué dijo la máquina con qué dijo la persona.
     */
    @Operation(summary = "Edita el resultado del análisis en semiautomático. Solo administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PutMapping("/api/v1/analisis/{id}/edicion")
    public AnalisisResponse editar(
            @PathVariable Long id, @Valid @RequestBody String edicionJson) {

        ProjectAnalysisEntity editado = analisisService.editar(
                id, comoResultado(edicionJson), UsuarioAutenticado.idActual());
        return AnalisisResponse.de(editado);
    }

    /** La edición tiene que encajar en el mismo esquema que el original. */
    private ResultadoDelAnalisis comoResultado(String json) {
        try {
            return objectMapper.readValue(json, ResultadoDelAnalisis.class);
        } catch (Exception noEncaja) {
            throw new BusinessRuleViolationException(
                    "La edición no tiene el formato del análisis");
        }
    }
}
