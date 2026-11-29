package com.textilcircular.usuarios_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Credenciales de inicio de sesión")
public class LoginRequestDTO {

    @NotBlank(message = "El correo es obligatorio")
    @Schema(example = "valentina@textilcircular.cl")
    private String email;

    @NotBlank(message = "La contraseña es obligatoria")
    @Schema(example = "telar2026")
    private String password;
}
