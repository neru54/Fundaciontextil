package com.textilcircular.usuarios_service.dto;

import com.textilcircular.usuarios_service.validation.RutValido;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/** Formulario "Quiero ser socia": los datos del perfil (heredados) más RUT y contraseña. */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@Schema(description = "Datos para registrar una nueva socia")
public class RegistroRequestDTO extends ActualizarUsuarioRequestDTO {

    @NotBlank(message = "El RUT es obligatorio")
    @RutValido
    @Schema(example = "12.345.678-5")
    private String rut;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, message = "La contraseña debe tener al menos 8 caracteres")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "La contraseña debe combinar letras y números")
    @Schema(example = "costura2026")
    private String password;

    public RegistroRequestDTO(String name, String rut, String email, String phone, String comuna,
            String workshopName, String password) {
        super(name, email, phone, comuna, workshopName);
        this.rut = rut;
        this.password = password;
    }
}
