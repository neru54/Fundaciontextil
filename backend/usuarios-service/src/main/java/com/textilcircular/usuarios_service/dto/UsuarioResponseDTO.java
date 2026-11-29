package com.textilcircular.usuarios_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Mismos campos que el modelo Partner de la app Android. Nunca incluye la contraseña. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Datos públicos de una socia")
public class UsuarioResponseDTO {

    @Schema(example = "1")
    private Long id;

    @Schema(example = "Valentina Silva")
    private String name;

    @Schema(example = "11111111-1")
    private String rut;

    @Schema(example = "valentina@textilcircular.cl")
    private String email;

    @Schema(example = "+56912345678")
    private String phone;

    @Schema(example = "Conchalí")
    private String comuna;

    @Schema(example = "Taller Manos del Telar")
    private String workshopName;

    @Schema(example = "TC-001")
    private String memberCode;
}
