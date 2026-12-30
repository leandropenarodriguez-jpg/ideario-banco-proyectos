package com.ideario.banco.project.api;

import com.ideario.banco.project.service.FichaIncompletaException;
import com.ideario.banco.shared.error.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Fallos propios de proyectos y adjuntos que necesitan un cuerpo distinto del
 * que produce el manejador global: uno lleva la lista de campos faltantes y el
 * otro llegaría como 500 por venir del contenedor y no del dominio.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class ProyectoExceptionHandler {

    @ExceptionHandler(FichaIncompletaException.class)
    ResponseEntity<ApiError> handleFichaIncompleta(
            FichaIncompletaException exception, HttpServletRequest request) {
        return cuerpo(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage(),
                request, exception.errores());
    }

    /**
     * El tope de subida lo aplica el contenedor antes de que la petición llegue
     * al controlador, así que sin este manejador un archivo demasiado grande
     * saldría como error interno en vez de como rechazo de negocio.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> handleArchivoDemasiadoGrande(
            MaxUploadSizeExceededException exception, HttpServletRequest request) {
        return cuerpo(HttpStatus.UNPROCESSABLE_ENTITY,
                "El archivo supera el tamaño máximo permitido de 20 MB", request, List.of());
    }

    private static ResponseEntity<ApiError> cuerpo(
            HttpStatus estado, String mensaje,
            HttpServletRequest request, List<com.ideario.banco.shared.error.ValidationError> errores) {
        return ResponseEntity.status(estado).body(new ApiError(
                Instant.now(), estado.value(), estado.getReasonPhrase(),
                mensaje, request.getRequestURI(), errores));
    }
}
