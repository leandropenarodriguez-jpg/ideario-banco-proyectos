package com.ideario.banco.shared.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Un 404 es un resultado previsto, no una avería: pedir el análisis de un
     * proyecto que todavía no lo tiene es el curso normal de la aplicación.
     *
     * <p>Antes se pasaba la excepción como último argumento, y eso hace que
     * SLF4J imprima la pila completa: unas ciento cincuenta líneas por cada
     * recurso inexistente. El efecto es el contrario del que se busca —el
     * registro se llena de ruido justo cuando hace falta leerlo para
     * diagnosticar algo de verdad—. Se conserva el identificador de incidente,
     * que sí sirve para cruzar lo que reporta un usuario con el registro, y se
     * anota el motivo en una línea.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException exception, HttpServletRequest request) {
        String incidentId = UUID.randomUUID().toString();
        LOGGER.warn("Recurso no encontrado. incidente={} path={} motivo={}",
                incidentId, request.getRequestURI(), exception.getMessage());
        return response(HttpStatus.NOT_FOUND, "Recurso no encontrado", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(StateConflictException.class)
    ResponseEntity<ApiError> handleStateConflict(StateConflictException exception, HttpServletRequest request) {
        return response(HttpStatus.CONFLICT, "Conflicto de estado", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(BusinessRuleViolationException.class)
    ResponseEntity<ApiError> handleBusinessRule(
            BusinessRuleViolationException exception, HttpServletRequest request) {
        return response(HttpStatus.UNPROCESSABLE_ENTITY, "Regla de negocio violada",
                exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(DomainAccessDeniedException.class)
    ResponseEntity<ApiError> handleDomainAccessDenied(
            DomainAccessDeniedException exception, HttpServletRequest request) {
        return response(HttpStatus.FORBIDDEN, "Acceso denegado", exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleSpringAccessDenied(
            AccessDeniedException exception, HttpServletRequest request) {
        return response(HttpStatus.FORBIDDEN, "Acceso denegado",
                "No tiene permisos para realizar esta operación", request, List.of());
    }

    @ExceptionHandler(SesionNoVigenteException.class)
    ResponseEntity<ApiError> handleSesionNoVigente(HttpServletRequest request) {
        return response(HttpStatus.UNAUTHORIZED, "No autorizado",
                "Autenticación requerida", request, List.of());
    }

    @ExceptionHandler(SolicitudInvalidaException.class)
    ResponseEntity<ApiError> handleSolicitudInvalida(
            SolicitudInvalidaException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                exception.getMessage(), request, List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ValidationError> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ValidationError(error.getField(), error.getDefaultMessage()))
                .toList();
        return response(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                "Revise los campos enviados", request, errors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException exception, HttpServletRequest request) {
        List<ValidationError> errors = exception.getConstraintViolations().stream()
                .map(violation -> new ValidationError(
                        violation.getPropertyPath().toString(), violation.getMessage()))
                .toList();
        return response(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                "Revise los campos enviados", request, errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                "El cuerpo de la solicitud no tiene un formato válido", request, List.of());
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MissingRequestHeaderException.class,
            MissingServletRequestPartException.class
    })
    ResponseEntity<ApiError> handleParametroFaltante(Exception exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                "Falta un parámetro o parte obligatoria en la solicitud", request, List.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> handleArchivoDemasiadoGrande(
            MaxUploadSizeExceededException exception, HttpServletRequest request) {
        return response(HttpStatus.PAYLOAD_TOO_LARGE, "Archivo demasiado grande",
                "El archivo supera el tamaño máximo permitido", request, List.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiError> handleTipoDeContenidoNoSoportado(
            HttpMediaTypeNotSupportedException exception, HttpServletRequest request) {
        return response(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de contenido no soportado",
                "El formato enviado no es compatible con este recurso", request, List.of());
    }

    /**
     * Una ruta inexistente es 404, no un error interno: sin esto acaba en el
     * manejador genérico y devuelve 500, que confunde al depurar y hace pasar
     * un error del cliente por una avería del servidor.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError> handleRutaInexistente(
            NoResourceFoundException exception, HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, "Recurso no encontrado",
                "La ruta solicitada no existe", request, List.of());
    }

    /** El método HTTP no está permitido para esa ruta. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiError> handleMetodoNoPermitido(
            HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
        return response(HttpStatus.METHOD_NOT_ALLOWED, "Método no permitido",
                "El método no está permitido para esta ruta", request, List.of());
    }

    /** Un parámetro con tipo incorrecto (p. ej. un identificador no numérico). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> handleTipoInvalido(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, "Solicitud inválida",
                "Alguno de los valores de la ruta no tiene el formato esperado",
                request, List.of());
    }

    /**
     * El stack trace completo va al log del servidor con el identificador del
     * incidente; al cliente solo llega ese identificador. Registrar únicamente
     * el tipo de la excepción haría indiagnosticable un error en producción.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        String incidentId = UUID.randomUUID().toString();
        LOGGER.error("Error interno no controlado. incidente={}", incidentId, exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno",
                "Ocurrió un error interno. Referencia: " + incidentId, request, List.of());
    }

    private static ResponseEntity<ApiError> response(
            HttpStatus status,
            String error,
            String message,
            HttpServletRequest request,
            List<ValidationError> errors) {
        return ResponseEntity.status(status).body(new ApiError(
                Instant.now(), status.value(), error, message, request.getRequestURI(), errors));
    }
}
