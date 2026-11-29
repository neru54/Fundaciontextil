package com.textilcircular.catalogo_service.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Prenda del catálogo. El nombre y la comuna de la socia se copian desde usuarios-service
 * al publicar, para listar el catálogo sin consultar el otro microservicio en cada prenda.
 */
@Entity
@Table(name = "productos")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false)
    private Integer price;

    @Column(nullable = false, length = 30)
    private String category;

    @Column(nullable = false)
    private Long partnerId;

    @Column(nullable = false, length = 60)
    private String partnerName;

    @Column(nullable = false, length = 60)
    private String partnerComuna;

    @Column(nullable = false, length = 60)
    private String ecoTag;

    @Column(nullable = false)
    private Double kgSaved;

    @Column(nullable = false)
    private Integer litersWater;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(nullable = false, length = 120)
    private String fabricOrigin;

    @Column(nullable = false)
    private Long colorHex;

    // Los bytes de la foto están en ProductoImagen (otra tabla): así listar el catálogo no los carga.
    // Aquí solo quedan los datos que el listado necesita para armar la URL.

    /** Tipo de la foto (image/jpeg...), o null si la prenda no tiene foto. */
    @Column(length = 50)
    private String imageContentType;

    /** Momento de la última foto subida (epoch ms). Va en la URL (?v=) para que la app no muestre una foto vieja en caché. */
    private Long imageVersion;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        createdAt = LocalDateTime.now();
    }
}
