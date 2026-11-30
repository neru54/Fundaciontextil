package com.textilcircular.common.docs;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

import java.util.List;

/**
 * Documentación OpenAPI (Swagger) común: datos del servicio + botón "Authorize" para pegar el token.
 * El servidor es "/" (relativo): "Try it out" llama al mismo host desde el que se abrió Swagger
 * (el gateway en AWS o localhost), y no a la dirección interna del servicio (localhost:8081/8082).
 */
public final class OpenApiComun {

    private OpenApiComun() {
    }

    public static OpenAPI conToken(String titulo, String descripcion) {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .servers(List.of(new Server().url("/")))
                .info(new Info().title(titulo).description(descripcion).version("1.0.0"));
    }
}
