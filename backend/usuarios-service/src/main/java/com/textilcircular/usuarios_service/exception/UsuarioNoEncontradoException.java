package com.textilcircular.usuarios_service.exception;

import org.springframework.http.HttpStatus;

import com.textilcircular.common.error.ErrorDeNegocio;

/** 404: la socia no existe. */
public class UsuarioNoEncontradoException extends ErrorDeNegocio {
    public UsuarioNoEncontradoException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
