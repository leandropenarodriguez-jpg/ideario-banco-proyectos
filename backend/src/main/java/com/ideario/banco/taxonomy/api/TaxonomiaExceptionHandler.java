package com.ideario.banco.taxonomy.api;

import com.ideario.banco.shared.error.ApiError;
import com.ideario.banco.taxonomy.service.CargaInvalidaException;
import com.ideario.banco.taxonomy.service.ReautenticacionInvalidaException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce los fallos propios de la carga de taxonomía. Se declara con
 * precedencia porque el manejador genérico convertiría estos casos en un 500
 * con identificador de incidente.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class TaxonomiaExceptionHandler {

    /** La carga se rechaza completa, con todos los errores y su ruta en el JSON. */
    @ExceptionHandler(CargaInvalidaException.class)
    ResponseEntity<ApiError> handleCargaInvalida(
            CargaInvalidaException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(new ApiError(
                Instant.now(),
                HttpStatus.UNPROCESSABLE_ENTITY.value(),
                HttpStatus.UNPROCESSABLE_ENTITY.getReasonPhrase(),
                exception.getMessage(),
                request.getRequestURI(),
                exception.errores()));
    }

    @ExceptionHandler(ReautenticacionInvalidaException.class)
    ResponseEntity<ApiError> handleReautenticacionInvalida(
            ReautenticacionInvalidaException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError(
                Instant.now(),
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                exception.getMessage(),
                request.getRequestURI(),
                List.of()));
    }
}
