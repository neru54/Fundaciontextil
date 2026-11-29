package com.textilcircular.usuarios_service.exception;

import org.springframework.http.HttpStatus;

import com.textilcircular.common.error.ErrorDeNegocio;

/** 401: correo o contraseña incorrectos (mismo mensaje en ambos casos). */
public class CredencialesInvalidasException extends ErrorDeNegocio {
    public CredencialesInvalidasException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
