package com.textilcircular.catalogo_service.exception;

import org.springframework.http.HttpStatus;

import com.textilcircular.common.error.ErrorDeNegocio;

/** 400: el partnerId enviado no corresponde a ninguna socia. */
public class SociaNoEncontradaException extends ErrorDeNegocio {
    public SociaNoEncontradaException(String message) {
        super(HttpStatus.BAD_REQUEST, "partnerId", message);
    }
}
