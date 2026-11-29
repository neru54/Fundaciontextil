package com.textilcircular.common.error;

import org.springframework.http.HttpStatus;

/** 503: otro microservicio no respondió (se informa en vez de dejar datos a medias). */
public class ServicioNoDisponibleException extends ErrorDeNegocio {
    public ServicioNoDisponibleException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message);
    }
}
