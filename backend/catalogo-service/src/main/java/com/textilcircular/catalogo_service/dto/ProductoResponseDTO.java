package com.textilcircular.catalogo_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Mismos campos que el modelo Product de la app Android (más partnerId e imageUrl). */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Prenda del catálogo")
public class ProductoResponseDTO {

    @Schema(example = "1")
    private Long id;

    @Schema(example = "Chaqueta Denim Upcycling")
    private String title;

    @Schema(example = "38990")
    private Integer price;

    @Schema(example = "Chaquetas")
    private String category;

    @Schema(example = "1")
    private Long partnerId;

    @Schema(example = "Valentina Silva")
    private String partnerName;

    @Schema(example = "Conchalí")
    private String partnerComuna;

    @Schema(example = "100% Jeans Recuperado")
    private String ecoTag;

    @Schema(example = "1.2")
    private Double kgSaved;

    @Schema(example = "14000")
    private Integer litersWater;

    private String description;

    private String fabricOrigin;

    @Schema(example = "4279978341")
    private Long colorHex;

    @Schema(description = "Fecha de publicación (epoch en milisegundos)", example = "1795184479117")
    private Long createdAt;

    @Schema(description = "Ruta relativa de la foto, o null si no tiene", example = "/api/productos/1/imagen")
    private String imageUrl;
}
