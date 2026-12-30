package com.ideario.banco.auth.api;

import com.ideario.banco.auth.service.CredencialesInvalidasException;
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

/**
 * Traduce el fallo de autenticación a 401.
 *
 * <p>Se declara aparte —y con precedencia— porque {@code GlobalExceptionHandler}
 * no se modifica y su manejador de {@code Exception} convertiría este caso en un
 * 500. La precedencia es necesaria: sin ella el manejador genérico atendería
 * primero y filtraría un identificador de incidente por cada intento fallido.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class AuthExceptionHandler {

    @ExceptionHandler(CredencialesInvalidasException.class)
    ResponseEntity<ApiError> handleCredencialesInvalidas(
            CredencialesInvalidasException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError(
                Instant.now(),
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                exception.getMessage(),
                request.getRequestURI(),
                List.of()));
    }
}
