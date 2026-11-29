package com.textilcircular.usuarios_service.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Respuesta de login y registro: los datos de la socia más el token de sesión.
 * \@JsonUnwrapped deja los campos de la socia al mismo nivel que "token" (JSON plano), que es lo que
 * espera la app: {"id":1,"name":"...",...,"token":"eyJ..."}.
 */
@Schema(description = "Socia con su token de sesión")
public record SesionResponseDTO(
        @JsonUnwrapped UsuarioResponseDTO socia,
        @Schema(description = "JWT para el header Authorization: Bearer <token>") String token) {
}
