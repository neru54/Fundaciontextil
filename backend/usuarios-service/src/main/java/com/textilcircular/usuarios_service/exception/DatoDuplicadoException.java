package com.textilcircular.usuarios_service.exception;

import org.springframework.http.HttpStatus;

import com.textilcircular.common.error.ErrorDeNegocio;

/** 409: correo o RUT ya registrado. campo = "email" o "rut", para que la app marque el input correcto. */
public class DatoDuplicadoException extends ErrorDeNegocio {
    public DatoDuplicadoException(String campo, String message) {
        super(HttpStatus.CONFLICT, campo, message);
    }
}
