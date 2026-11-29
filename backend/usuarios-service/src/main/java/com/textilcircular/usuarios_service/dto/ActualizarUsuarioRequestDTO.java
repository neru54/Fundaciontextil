package com.textilcircular.usuarios_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Datos editables del perfil (el RUT y la contraseña no se cambian aquí).
 * RegistroRequestDTO extiende esta clase: las mismas reglas que el formulario de la app, definidas una vez.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Datos editables del perfil de una socia")
public class ActualizarUsuarioRequestDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(min = 3, max = 60, message = "El nombre debe tener entre 3 y 60 caracteres")
    @Pattern(regexp = "^[A-Za-zÁÉÍÓÚáéíóúÑñÜü' ]+$", message = "El nombre solo puede contener letras y espacios")
    @Schema(example = "Ana Rojas")
    private String name;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "Ingresa un correo válido (ej: nombre@correo.cl)")
    @Schema(example = "ana@correo.cl")
    private String email;

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = "^(\\+?56)?[ ]?9[ -]?\\d{4}[ -]?\\d{4}$", message = "Ingresa un celular válido (ej: +56 9 1234 5678)")
    @Schema(example = "+56987654321")
    private String phone;

    @NotBlank(message = "La comuna es obligatoria")
    @Size(max = 60, message = "La comuna no puede superar los 60 caracteres")
    @Schema(example = "Recoleta")
    private String comuna;

    @NotBlank(message = "El nombre del taller es obligatorio")
    @Size(min = 3, max = 60, message = "El nombre del taller debe tener entre 3 y 60 caracteres")
    @Schema(example = "Taller Hilos del Norte")
    private String workshopName;
}
