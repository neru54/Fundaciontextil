package com.textilcircular.common.error;

import org.springframework.http.HttpStatus;

/** 403: token válido, pero el recurso es de otra socia. */
public class AccesoDenegadoException extends ErrorDeNegocio {

    public AccesoDenegadoException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }

    /** Lanza 403 si la socia autenticada no es la dueña del recurso. */
    public static void siNoEsDuena(Long sociaAutenticada, Long duenaDelRecurso, String mensaje) {
        if (!sociaAutenticada.equals(duenaDelRecurso)) {
            throw new AccesoDenegadoException(mensaje);
        }
    }
}
