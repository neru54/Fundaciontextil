package com.textilcircular.catalogo_service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.Test;

import com.textilcircular.common.error.NoAutenticadoException;
import com.textilcircular.catalogo_service.security.JwtService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** catalogo-service debe aceptar los tokens que emite usuarios-service (mismo secreto e issuer). */
class JwtServiceTest {

    private static final String SECRETO = "secreto-de-prueba-de-al-menos-32-bytes!!";
    private final JwtService jwt = new JwtService(SECRETO);

    /** Mismo formato que JwtService.emitir() de usuarios-service. */
    private String token(String secreto, String issuer, Long socia, long segundosDeVida) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .issuer(issuer)
                .subject(String.valueOf(socia))
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plusSeconds(segundosDeVida)))
                .signWith(Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Test
    void aceptaTokenDeUsuariosService() {
        assertEquals(3L, jwt.sociaAutenticada("Bearer " + token(SECRETO, "textil-circular", 3L, 3600)));
    }

    @Test
    void rechazaTokenSinHeaderVencidoDeOtroSecretoOOtroEmisor() {
        assertThrows(NoAutenticadoException.class, () -> jwt.sociaAutenticada(null));
        assertThrows(NoAutenticadoException.class,
                () -> jwt.sociaAutenticada("Bearer " + token(SECRETO, "textil-circular", 3L, -60)));
        assertThrows(NoAutenticadoException.class,
                () -> jwt.sociaAutenticada("Bearer " + token("otro-secreto-distinto-de-al-menos-32-bytes", "textil-circular", 3L, 3600)));
        assertThrows(NoAutenticadoException.class,
                () -> jwt.sociaAutenticada("Bearer " + token(SECRETO, "otra-app", 3L, 3600)));
    }
}
