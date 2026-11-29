package com.textilcircular.usuarios_service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.textilcircular.common.error.AccesoDenegadoException;
import com.textilcircular.common.error.NoAutenticadoException;
import com.textilcircular.usuarios_service.security.JwtService;

import io.jsonwebtoken.security.WeakKeyException;

class JwtServiceTest {

    private static final String SECRETO = "secreto-de-prueba-de-al-menos-32-bytes!!";
    private final JwtService jwt = new JwtService(SECRETO, 168);

    @Test
    void tokenEmitidoIdentificaALaSocia() {
        String token = jwt.emitir(7L);

        assertEquals(7L, jwt.sociaAutenticada("Bearer " + token));
    }

    @Test
    void sinHeaderOSinBearerEs401() {
        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada(null));
        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada(""));
        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada(jwt.emitir(7L)));
    }

    @Test
    void tokenAlteradoEs401() {
        String token = jwt.emitir(7L);
        // Se cambia el primer carácter de la firma (la parte después del último punto).
        // No el último: en Base64 sus bits finales son relleno y el cambio podría no alterar la firma
        int i = token.lastIndexOf('.') + 1;
        char c = token.charAt(i);
        String alterado = token.substring(0, i) + (c == 'A' ? 'B' : 'A') + token.substring(i + 1);

        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada("Bearer " + alterado));
        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada("Bearer no-es-un-jwt"));
    }

    @Test
    void tokenFirmadoConOtroSecretoEs401() {
        String ajeno = new JwtService("otro-secreto-distinto-de-al-menos-32-bytes", 168).emitir(7L);

        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada("Bearer " + ajeno));
    }

    @Test
    void tokenExpiradoEs401() {
        String vencido = new JwtService(SECRETO, -1).emitir(7L);

        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada("Bearer " + vencido));
    }

    @Test
    void secretoCortoNoPermiteArrancar() {
        assertThrows(WeakKeyException.class, () -> new JwtService("corto", 168));
    }

    @Test
    void soloLaDuenaAccedeASuRecurso() {
        assertDoesNotThrow(() -> AccesoDenegadoException.siNoEsDuena(7L, 7L, "x"));
        assertThrows(AccesoDenegadoException.class, () -> AccesoDenegadoException.siNoEsDuena(7L, 8L, "x"));
    }
}
