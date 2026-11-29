package com.textilcircular.catalogo_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import com.textilcircular.common.error.ManejadorErroresBase;
import com.textilcircular.common.error.RespuestaError;

/** Manejador común (ManejadorErroresBase) más lo exclusivo del catálogo: el tamaño de la foto. */
@RestControllerAdvice
public class ManejadorGlobal extends ManejadorErroresBase {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<RespuestaError> handleImagenGrande(MaxUploadSizeExceededException e) {
        return construir(HttpStatus.PAYLOAD_TOO_LARGE, "La foto no puede superar los 5 MB", null);
    }
}
