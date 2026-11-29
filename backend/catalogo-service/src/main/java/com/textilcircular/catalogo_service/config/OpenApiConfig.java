package com.textilcircular.catalogo_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.textilcircular.common.docs.OpenApiComun;

import io.swagger.v3.oas.models.OpenAPI;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI catalogoOpenApi() {
        return OpenApiComun.conToken("Textil Circular - Catálogo Service", "Catálogo de prendas upcycling publicadas por las socias de la Fundación Textil Circular");
    }
}
