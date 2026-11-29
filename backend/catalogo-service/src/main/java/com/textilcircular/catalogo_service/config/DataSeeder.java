package com.textilcircular.catalogo_service.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.textilcircular.catalogo_service.model.Producto;
import com.textilcircular.catalogo_service.model.ProductoImagen;
import com.textilcircular.catalogo_service.repository.ProductoRepository;
import com.textilcircular.catalogo_service.repository.ProductoImagenRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Prendas de ejemplo (las mismas de SampleData en la app), con foto (src/main/resources/seed-images,
 * créditos en CREDITOS.md). partnerId 1, 2 y 3 corresponden a las socias que carga usuarios-service.
 * Solo se cargan con la tabla vacía. Activo por defecto en desarrollo; en el perfil "prod" se apaga
 * salvo SEED_DEMO_DATA=true.
 */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    static final String CARPETA_FOTOS = "seed-images/";

    private final ProductoRepository repository;
    private final ProductoImagenRepository imagenRepository;

    record Ejemplo(String title, int price, String category, Long partnerId, String partnerName,
            String partnerComuna, String ecoTag, double kgSaved, int litersWater, String description,
            String fabricOrigin, long colorHex, String foto) {
    }

    static final List<Ejemplo> EJEMPLOS = List.of(
            new Ejemplo("Chaqueta Denim Upcycling", 38990, "Chaquetas", 1L, "Valentina Silva", "Conchalí",
                    "100% Jeans Recuperado", 1.2, 14000,
                    "Chaqueta única confeccionada combinando diferentes tonos de mezclilla rescatada de prendas en desuso. Corte moderno y forro interior de algodón.",
                    "Fardos de mezclilla clasificados en Conchalí", 0xFF1B4965L, "chaqueta-denim.jpg"),
            new Ejemplo("Bolso Tote de Lona y Cuero Vegano", 18500, "Bolsos", 2L, "Carmen Morales", "Paine",
                    "Lona Industrial Rescatada", 0.7, 4500,
                    "Bolso amplio de alta durabilidad, elaborado con excedentes de tapicería y correas de algodón trenzado reforzadas.",
                    "Mermas de talleres de tapicería en la zona sur", 0xFF2B580CL, "bolso-tote.jpg"),
            new Ejemplo("Banano Urbano Eco-Ripstop", 14990, "Accesorios", 3L, "Camila Henríquez", "Recoleta",
                    "Nylon Técnico Reutilizado", 0.4, 3200,
                    "Banano impermeable con tres compartimientos, confeccionado con retazos de carpas de montaña y forro de paraguas reciclados.",
                    "Excedentes de talleres de equipo outdoor", 0xFFD4A373L, "banano.jpg"),
            new Ejemplo("Cojín Decorativo Patchwork Telar", 12000, "Decoración", 1L, "Valentina Silva", "Conchalí",
                    "Retazos Mixtos Algodón/Lino", 0.8, 6000,
                    "Funda de cojín con diseño geométrico contemporáneo. Relleno con borra textil triturada de descarte limpio.",
                    "Retazos de talleres textiles familiares", 0xFF8338ECL, "cojin-patchwork.jpg"),
            new Ejemplo("Bufanda Telar Tradicional en Lana", 22000, "Accesorios", 2L, "Carmen Morales", "Paine",
                    "Lana Hilada Reclaimed", 0.5, 8000,
                    "Tejida a mano en telar de cuatro cuadros con hilado rescatado de sobrantes de hilandería en la zona central.",
                    "Sobrantes de hilandería artesanal", 0xFFBC6C25L, "bufanda-lana.jpg"),
            new Ejemplo("Pack Creativo Retazos Clasificados 2kg", 9900, "Retazos", 1L, "Valentina Silva", "Conchalí",
                    "Cero Desperdicio Textil", 2.0, 18000,
                    "Bolsa de 2 kg con cortes limpios de lino, gabardina y mezclilla listos para costureras, artistas y amantes del upcycling.",
                    "Cortes de orilla de talleres de confección", 0xFF028090L, "pack-retazos.jpg"));

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        for (Ejemplo e : EJEMPLOS) {
            Producto p = crear(e);
            byte[] foto = leerFoto(e.foto());
            if (foto != null) {
                p.setImageContentType("image/jpeg");
                p.setImageVersion(System.currentTimeMillis());
            }
            Producto guardada = repository.save(p);
            if (foto != null) {
                imagenRepository.save(new ProductoImagen(guardada.getId(), foto));
            }
        }
        log.info("Prendas de ejemplo cargadas en el catálogo (con foto)");
    }

    private Producto crear(Ejemplo e) {
        Producto p = new Producto();
        p.setTitle(e.title());
        p.setPrice(e.price());
        p.setCategory(e.category());
        p.setPartnerId(e.partnerId());
        p.setPartnerName(e.partnerName());
        p.setPartnerComuna(e.partnerComuna());
        p.setEcoTag(e.ecoTag());
        p.setKgSaved(e.kgSaved());
        p.setLitersWater(e.litersWater());
        p.setDescription(e.description());
        p.setFabricOrigin(e.fabricOrigin());
        p.setColorHex(e.colorHex());
        return p;
    }

    /** null si la foto no está en el JAR: la prenda queda sin foto, pero el servicio arranca igual. */
    private byte[] leerFoto(String archivo) {
        try (InputStream in = new ClassPathResource(CARPETA_FOTOS + archivo).getInputStream()) {
            return in.readAllBytes();
        } catch (IOException ex) {
            log.warn("No se encontró la foto de ejemplo {}: {}", archivo, ex.getMessage());
            return null;
        }
    }
}
