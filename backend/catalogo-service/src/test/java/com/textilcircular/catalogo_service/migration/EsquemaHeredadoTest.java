package com.textilcircular.catalogo_service.migration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Migración V2 real sobre H2, partiendo de una base creada por una versión antigua del proyecto. */
class EsquemaHeredadoTest {

    private Connection conexion;
    private JdbcTemplate jdbc;

    @BeforeEach
    void baseAntigua() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        conexion = ds.getConnection();
        jdbc = new JdbcTemplate(ds);
        // Base antigua: foto en productos.image, sin image_version (así venía la base del zip)
        jdbc.execute("CREATE TABLE productos (id BIGINT PRIMARY KEY, title VARCHAR(60), image BLOB, image_content_type VARCHAR(50))");
        // producto_imagenes ya la creó V1 (CREATE TABLE IF NOT EXISTS)
        jdbc.execute("CREATE TABLE producto_imagenes (producto_id BIGINT PRIMARY KEY, datos BLOB NOT NULL)");
        jdbc.update("INSERT INTO productos (id, title, image, image_content_type) VALUES (1, 'Chaqueta', ?, 'image/jpeg')", (Object) new byte[] { 1, 1, 1 });
        jdbc.update("INSERT INTO productos (id, title, image, image_content_type) VALUES (2, 'Bolso', ?, 'image/png')", (Object) new byte[] { 2, 2 });
        jdbc.update("INSERT INTO productos (id, title) VALUES (3, 'Sin foto')");
        // Como si un intento anterior se hubiera cortado: la prenda 2 ya estaba copiada
        jdbc.update("INSERT INTO producto_imagenes VALUES (2, ?)", (Object) new byte[] { 2, 2 });
    }

    @AfterEach
    void cerrar() throws Exception {
        conexion.close();
    }

    @Test
    void agregaColumnasFaltantesYMueveLasFotosSinDuplicar() throws Exception {
        assertFalse(V2__EsquemaHeredado.existeColumna(conexion, "productos", "image_version"));

        V2__EsquemaHeredado.migrar(conexion);

        assertTrue(V2__EsquemaHeredado.existeColumna(conexion, "productos", "image_version"));
        assertFalse(V2__EsquemaHeredado.existeColumna(conexion, "productos", "image"));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM producto_imagenes", Integer.class));
        assertArrayEquals(new byte[] { 1, 1, 1 },
                jdbc.queryForObject("SELECT datos FROM producto_imagenes WHERE producto_id = 1", byte[].class));
        // El tipo de cada foto se conserva en productos
        assertEquals("image/png", jdbc.queryForObject("SELECT image_content_type FROM productos WHERE id = 2", String.class));
    }

    @Test
    void enUnaBaseAlDiaNoHaceNada() throws Exception {
        V2__EsquemaHeredado.migrar(conexion);

        assertDoesNotThrow(() -> V2__EsquemaHeredado.migrar(conexion));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM producto_imagenes", Integer.class));
    }
}
