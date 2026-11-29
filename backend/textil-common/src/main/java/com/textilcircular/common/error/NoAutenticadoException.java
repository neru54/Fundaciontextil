package com.textilcircular.common.error;

import org.springframework.http.HttpStatus;

/** 401: falta el token, expiró o es inválido. */
public class NoAutenticadoException extends ErrorDeNegocio {
    public NoAutenticadoException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
