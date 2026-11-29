package com.textilcircular.catalogo_service.exception;

import org.springframework.http.HttpStatus;

import com.textilcircular.common.error.ErrorDeNegocio;

/** 400: regla de negocio que no cubre Bean Validation (ej: categoría fuera de la lista, foto inválida). */
public class CampoInvalidoException extends ErrorDeNegocio {
    public CampoInvalidoException(String campo, String message) {
        super(HttpStatus.BAD_REQUEST, campo, message);
    }
}
