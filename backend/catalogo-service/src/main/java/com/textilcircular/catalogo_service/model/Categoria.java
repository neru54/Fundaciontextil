package com.textilcircular.catalogo_service.model;

import java.util.List;

/**
 * Categorías del catálogo: única definición en el backend (validación, Swagger y GET /api/productos/categorias).
 * La app tiene su propia copia en ProductCategories (para funcionar sin conexión); si se agrega una aquí,
 * hay que agregarla allá también.
 */
public final class Categoria {

    public static final String CHAQUETAS = "Chaquetas";
    public static final String BOLSOS = "Bolsos";
    public static final String ACCESORIOS = "Accesorios";
    public static final String DECORACION = "Decoración";
    public static final String RETAZOS = "Retazos";

    public static final List<String> VALORES = List.of(CHAQUETAS, BOLSOS, ACCESORIOS, DECORACION, RETAZOS);

    private Categoria() {
    }

    public static boolean esValida(String categoria) {
        return VALORES.contains(categoria);
    }
}
