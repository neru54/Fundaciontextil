package com.textilcircular.usuarios_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.textilcircular.common.docs.OpenApiComun;

import io.swagger.v3.oas.models.OpenAPI;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI usuariosOpenApi() {
        return OpenApiComun.conToken("Textil Circular - Usuarios Service", "Registro, inicio de sesión y perfil de las socias de la Fundación Textil Circular");
    }
}
