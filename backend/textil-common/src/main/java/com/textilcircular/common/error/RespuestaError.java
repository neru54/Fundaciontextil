package com.textilcircular.common.error;

import java.util.Map;

/**
 * Cuerpo de todas las respuestas de error de la API. La app Android lo lee (ApiErrorDto):
 * fieldErrors = mensaje por campo del formulario, o null.
 */
public record RespuestaError(int status, String message, Map<String, String> fieldErrors, String timestamp) {
}
