package com.textilcircular.usuarios_service.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.textilcircular.common.seguridad.ValidadorJwt;

import io.jsonwebtoken.Jwts;

/**
 * Token de sesión: usuarios-service lo emite al iniciar sesión o registrarse (la validación es común,
 * ver ValidadorJwt). catalogo-service lo valida con el mismo secreto (JWT_SECRET).
 */
@Service
public class JwtService extends ValidadorJwt {

    private final Duration duracion;

    public JwtService(@Value("${app.jwt.secret}") String secreto,
            @Value("${app.jwt.expiration-hours:168}") long horas) {
        super(secreto);
        this.duracion = Duration.ofHours(horas);
    }

    public String emitir(Long sociaId) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(sociaId))
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plus(duracion)))
                .signWith(clave)
                .compact();
    }
}
