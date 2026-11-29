package com.textilcircular.catalogo_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Nombre y comuna de la socia, que el catálogo guarda copiados en cada prenda. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Datos de la socia copiados en sus prendas")
public class DatosSociaDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 60, message = "El nombre no puede superar los 60 caracteres")
    private String name;

    @NotBlank(message = "La comuna es obligatoria")
    @Size(max = 60, message = "La comuna no puede superar los 60 caracteres")
    private String comuna;
}
