package com.textilcircular.common.error;

import org.springframework.http.HttpStatus;

/**
 * Base de los errores de negocio de la API. Cada error declara su código HTTP (y, si corresponde, el campo
 * del formulario al que se refiere), así un único manejador los convierte en respuesta: agregar un error
 * nuevo no requiere tocar ManejadorErroresBase.
 */
public abstract class ErrorDeNegocio extends RuntimeException {

    private final HttpStatus status;
    private final String campo;

    protected ErrorDeNegocio(HttpStatus status, String message) {
        this(status, null, message);
    }

    /** campo: nombre del input al que se refiere (la app muestra el mensaje bajo ese campo). */
    protected ErrorDeNegocio(HttpStatus status, String campo, String message) {
        super(message);
        this.status = status;
        this.campo = campo;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCampo() {
        return campo;
    }
}
