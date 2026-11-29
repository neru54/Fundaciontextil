package com.textilcircular.catalogo_service.dto;

import com.textilcircular.catalogo_service.model.Categoria;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Mismas reglas que el formulario "Publicar Nueva Prenda" de la app.
 * kgSaved, litersWater, fabricOrigin, colorHex y description son opcionales: si no vienen
 * se usan los mismos valores por defecto que usa la app al publicar.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Datos para publicar o editar una prenda")
public class ProductoRequestDTO {

    @NotBlank(message = "El nombre de la prenda es obligatorio")
    @Size(min = 3, max = 60, message = "El nombre de la prenda debe tener entre 3 y 60 caracteres")
    @Schema(example = "Chaleco de Lana Reciclada")
    private String title;

    @NotNull(message = "El precio es obligatorio")
    @Min(value = 1000, message = "El precio mínimo es $1.000")
    @Max(value = 2000000, message = "El precio máximo es $2.000.000")
    @Schema(example = "24990")
    private Integer price;

    @NotBlank(message = "Selecciona una categoría")
    @Schema(example = "Chaquetas", allowableValues = { Categoria.CHAQUETAS, Categoria.BOLSOS, Categoria.ACCESORIOS,
            Categoria.DECORACION, Categoria.RETAZOS })
    private String category;

    @NotNull(message = "La socia es obligatoria")
    @Schema(description = "ID de la socia en usuarios-service", example = "1")
    private Long partnerId;

    @NotBlank(message = "El material rescatado es obligatorio")
    @Size(min = 3, max = 60, message = "El material rescatado debe tener entre 3 y 60 caracteres")
    @Schema(example = "Lana Hilada Reclaimed")
    private String ecoTag;

    @Size(max = 300, message = "La descripción no puede superar los 300 caracteres")
    @Schema(example = "Chaleco tejido a mano con lana rescatada de sobrantes de hilandería.")
    private String description;

    @DecimalMin(value = "0.0", message = "Los kg rescatados no pueden ser negativos")
    @Schema(example = "0.9")
    private Double kgSaved;

    @Min(value = 0, message = "Los litros ahorrados no pueden ser negativos")
    @Schema(example = "10000")
    private Integer litersWater;

    @Size(max = 120, message = "El origen de la tela no puede superar los 120 caracteres")
    @Schema(example = "Mermas textiles clasificadas en taller")
    private String fabricOrigin;

    @Schema(description = "Color ARGB de la tarjeta, como en Compose (0xFF00A896 = 4278233238)", example = "4278233238")
    private Long colorHex;
}
