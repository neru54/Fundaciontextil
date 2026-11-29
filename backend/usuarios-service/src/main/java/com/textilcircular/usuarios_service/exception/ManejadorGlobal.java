package com.textilcircular.usuarios_service.exception;

import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.textilcircular.common.error.ManejadorErroresBase;

/** Todos los casos de usuarios-service están cubiertos por el manejador común (ver ManejadorErroresBase). */
@RestControllerAdvice
public class ManejadorGlobal extends ManejadorErroresBase {
}
