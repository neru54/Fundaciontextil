package com.textilcircular.catalogo_service.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.textilcircular.common.seguridad.ValidadorJwt;

/** Valida el token que emite usuarios-service (mismo JWT_SECRET). Este servicio no emite tokens. */
@Service
public class JwtService extends ValidadorJwt {

    public JwtService(@Value("${app.jwt.secret}") String secreto) {
        super(secreto);
    }
}
