package com.textilcircular.catalogo_service.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.textilcircular.catalogo_service.model.Producto;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, Long> {

    /** Más recientes primero, igual que el catálogo de la app. */
    List<Producto> findAllByOrderByCreatedAtDescIdAsc();

    List<Producto> findByPartnerIdOrderByCreatedAtDescIdAsc(Long partnerId);

    /** Actualiza el nombre y la comuna copiados en todas las prendas de una socia (cambió su perfil). */
    @Modifying
    @Query("UPDATE Producto p SET p.partnerName = :nombre, p.partnerComuna = :comuna WHERE p.partnerId = :partnerId")
    int actualizarDatosSocia(@Param("partnerId") Long partnerId, @Param("nombre") String nombre,
            @Param("comuna") String comuna);

    /**
     * Búsqueda del catálogo: categoría opcional y texto opcional en título, socia, comuna o material
     * (los mismos campos que el buscador de la app). :texto llega con % y _ escapados con "!"
     * (ver ProductoService.escaparLike); se usa "!" y no la barra invertida porque en MySQL
     * esa barra dentro de un literal SQL escapa la comilla.
     */
    @Query("""
            SELECT p FROM Producto p
            WHERE (:category IS NULL OR p.category = :category)
              AND (:texto IS NULL
                   OR LOWER(p.title) LIKE LOWER(CONCAT('%', :texto, '%')) ESCAPE '!'
                   OR LOWER(p.partnerName) LIKE LOWER(CONCAT('%', :texto, '%')) ESCAPE '!'
                   OR LOWER(p.partnerComuna) LIKE LOWER(CONCAT('%', :texto, '%')) ESCAPE '!'
                   OR LOWER(p.ecoTag) LIKE LOWER(CONCAT('%', :texto, '%')) ESCAPE '!')
            ORDER BY p.createdAt DESC, p.id ASC
            """)
    List<Producto> buscar(@Param("category") String category, @Param("texto") String texto);
}
