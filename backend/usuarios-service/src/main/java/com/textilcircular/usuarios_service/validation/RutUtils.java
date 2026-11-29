package com.textilcircular.usuarios_service.validation;

/** Mismo algoritmo que ValidationRules.rut() de la app Android. */
public final class RutUtils {

    private RutUtils() {
    }

    public static boolean esValido(String rut) {
        String limpio = limpiar(rut);
        if (limpio.length() < 8 || limpio.length() > 9) {
            return false;
        }
        String cuerpo = limpio.substring(0, limpio.length() - 1);
        char dv = limpio.charAt(limpio.length() - 1);
        if (!cuerpo.chars().allMatch(Character::isDigit) || !(Character.isDigit(dv) || dv == 'K')) {
            return false;
        }
        return calcularDv(cuerpo) == dv;
    }

    /** "12.345.678-5" -> "12345678-5" */
    public static String normalizar(String rut) {
        String limpio = limpiar(rut);
        if (limpio.length() < 2) {
            return limpio;
        }
        return limpio.substring(0, limpio.length() - 1) + "-" + limpio.charAt(limpio.length() - 1);
    }

    static char calcularDv(String cuerpo) {
        int suma = 0;
        int multiplicador = 2;
        for (int i = cuerpo.length() - 1; i >= 0; i--) {
            suma += (cuerpo.charAt(i) - '0') * multiplicador;
            multiplicador = multiplicador == 7 ? 2 : multiplicador + 1;
        }
        int resto = 11 - (suma % 11);
        if (resto == 11) {
            return '0';
        }
        if (resto == 10) {
            return 'K';
        }
        return (char) ('0' + resto);
    }

    private static String limpiar(String rut) {
        return rut.replace(".", "").replace("-", "").trim().toUpperCase();
    }
}
