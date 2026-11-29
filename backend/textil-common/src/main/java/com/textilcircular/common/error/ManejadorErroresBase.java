package com.textilcircular.common.error;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;

import jakarta.servlet.ServletException;
import lombok.extern.slf4j.Slf4j;

/**
 * Manejo de errores común a los microservicios. Cada servicio declara su propio
 * "@RestControllerAdvice class ManejadorGlobal extends ManejadorErroresBase" (Spring encuentra los
 * @ExceptionHandler heredados) y solo agrega los casos que son exclusivos de él.
 */
@Slf4j
public abstract class ManejadorErroresBase {

    /** Errores de negocio (404, 409, 401, 403, 503...): cada uno trae su código y, si aplica, su campo. */
    @ExceptionHandler(ErrorDeNegocio.class)
    public ResponseEntity<RespuestaError> handleNegocio(ErrorDeNegocio e) {
        if (e.getStatus().is5xxServerError()) {
            log.error(e.getMessage());
        }
        Map<String, String> campos = e.getCampo() != null ? Map.of(e.getCampo(), e.getMessage()) : null;
        return construir(e.getStatus(), e.getMessage(), campos);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RespuestaError> handleValidacion(MethodArgumentNotValidException e) {
        // Un mensaje por campo, para que la app los muestre bajo cada input
        Map<String, String> campos = new LinkedHashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            campos.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return construir(HttpStatus.BAD_REQUEST, "Hay campos con errores", campos);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<RespuestaError> handleJsonInvalido(HttpMessageNotReadableException e) {
        log.warn("JSON inválido: {}", e.getMessage());
        return construir(HttpStatus.BAD_REQUEST, "El cuerpo de la solicitud no es un JSON válido", null);
    }

    /** Ej: GET /api/productos/abc (el id debe ser numérico). */
    @ExceptionHandler(TypeMismatchException.class)
    public ResponseEntity<RespuestaError> handleTipoInvalido(TypeMismatchException e) {
        return construir(HttpStatus.BAD_REQUEST, "Hay un parámetro con formato inválido", null);
    }

    /** Respaldo: una restricción UNIQUE de la base que no detectó la validación previa. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<RespuestaError> handleIntegridad(DataIntegrityViolationException e) {
        log.warn("Violación de integridad: {}", e.getMostSpecificCause().getMessage());
        return construir(HttpStatus.CONFLICT, "Los datos entran en conflicto con un registro existente", null);
    }

    /**
     * Errores que Spring ya clasifica con su código (404 ruta inexistente, 405 método no permitido,
     * 415 tipo de contenido, parte multipart faltante...). Sin esto, el catch-all los convertía en 500.
     */
    @ExceptionHandler({ ServletException.class, ErrorResponseException.class })
    public ResponseEntity<RespuestaError> handleSpring(Exception e) {
        if (e instanceof ErrorResponse conCodigo) {
            HttpStatus status = HttpStatus.resolve(conCodigo.getStatusCode().value());
            if (status != null && status.is4xxClientError()) {
                return construir(status, mensajePara(status), null);
            }
        }
        return handleGeneral(e);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<RespuestaError> handleGeneral(Exception e) {
        log.error("Error inesperado", e);
        return construir(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado en el servidor", null);
    }

    protected ResponseEntity<RespuestaError> construir(HttpStatus status, String mensaje, Map<String, String> campos) {
        return ResponseEntity.status(status)
                .body(new RespuestaError(status.value(), mensaje, campos, LocalDateTime.now().toString()));
    }

    private static String mensajePara(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "Recurso no encontrado";
            case METHOD_NOT_ALLOWED -> "Método HTTP no permitido para esta ruta";
            case UNSUPPORTED_MEDIA_TYPE -> "Tipo de contenido no soportado";
            default -> "Solicitud inválida";
        };
    }
}
