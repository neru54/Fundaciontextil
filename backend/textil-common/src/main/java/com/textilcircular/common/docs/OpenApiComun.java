package com.textilcircular.common.docs;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;

/** Documentación OpenAPI (Swagger) común: datos del servicio + botón "Authorize" para pegar el token. */
public final class OpenApiComun {

    private OpenApiComun() {
    }

    public static OpenAPI conToken(String titulo, String descripcion) {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .info(new Info().title(titulo).description(descripcion).version("1.0.0"));
    }
}
