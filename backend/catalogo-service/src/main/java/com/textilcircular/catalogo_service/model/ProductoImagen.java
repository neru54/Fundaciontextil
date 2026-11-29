package com.textilcircular.catalogo_service.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Bytes de la foto de una prenda, en su propia tabla (misma clave que la prenda).
 *
 * Antes estaban en una columna de Producto marcada LAZY, pero Hibernate ignora LAZY en atributos
 * simples si no se activa el "bytecode enhancement": cada listado del catálogo traía todas las fotos
 * desde la base. Separada, la foto solo se lee en GET /api/productos/{id}/imagen.
 */
@Entity
@Table(name = "producto_imagenes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductoImagen {

    /** Mismo id que la prenda (relación 1 a 1 por clave). */
    @Id
    @Column(name = "producto_id")
    private Long productoId;

    /** Hasta 5 MB (el máximo que acepta la subida). En MySQL queda como MEDIUMBLOB. */
    @Lob
    @Column(nullable = false, length = 5 * 1024 * 1024)
    private byte[] datos;
}
