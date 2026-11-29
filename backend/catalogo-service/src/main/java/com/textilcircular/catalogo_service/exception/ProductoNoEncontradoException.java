package com.textilcircular.catalogo_service.exception;

import org.springframework.http.HttpStatus;

import com.textilcircular.common.error.ErrorDeNegocio;

/** 404: la prenda no existe o no tiene foto. */
public class ProductoNoEncontradoException extends ErrorDeNegocio {
    public ProductoNoEncontradoException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
