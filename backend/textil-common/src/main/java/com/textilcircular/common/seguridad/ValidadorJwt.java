package com.textilcircular.common.seguridad;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import com.textilcircular.common.error.NoAutenticadoException;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Validación del token de sesión (JWT HS256), común a los microservicios: todos comparten JWT_SECRET.
 * usuarios-service lo extiende para además emitir tokens; catalogo-service solo valida.
 * subject = id de la socia.
 */
public class ValidadorJwt {

    public static final String ISSUER = "textil-circular";
    private static final String PREFIJO = "Bearer ";

    protected final SecretKey clave;

    public ValidadorJwt(String secreto) {
        // Lanza WeakKeyException al arrancar si el secreto tiene menos de 32 bytes
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
    }

    /** Id de la socia del header "Authorization: Bearer <token>"; 401 si falta, expiró o es inválido. */
    public Long sociaAutenticada(String authorization) {
        if (authorization == null || !authorization.startsWith(PREFIJO)) {
            throw new NoAutenticadoException("Debes iniciar sesión para realizar esta acción");
        }
        try {
            String subject = Jwts.parser()
                    .verifyWith(clave)
                    .requireIssuer(ISSUER)
                    .build()
                    .parseSignedClaims(authorization.substring(PREFIJO.length()).trim())
                    .getPayload()
                    .getSubject();
            return Long.valueOf(subject);
        } catch (JwtException | IllegalArgumentException e) {
            throw new NoAutenticadoException("Tu sesión expiró o no es válida. Inicia sesión nuevamente");
        }
    }
}
