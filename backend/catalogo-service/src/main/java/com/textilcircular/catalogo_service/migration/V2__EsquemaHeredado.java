package com.textilcircular.catalogo_service.migration;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Migración Flyway V2 (en Java, no en SQL): pone al día las bases creadas por Hibernate (ddl-auto=update)
 * antes de usar Flyway, que pueden estar en distintos estados según la versión del proyecto con que nacieron.
 *
 *  - Si falta productos.image_content_type o productos.image_version: las agrega.
 *  - Si sigue existiendo productos.image (la foto antes de separarla): copia las fotos a producto_imagenes
 *    (sin duplicar) y elimina esa columna.
 *
 * Es en Java porque MySQL no admite "ADD COLUMN IF NOT EXISTS": hay que mirar los metadatos antes de
 * cambiar algo. En una base nueva o ya al día (como la de AWS) no hace nada.
 * El nombre de la clase (V2__...) es el que Flyway usa como versión; Spring Boot la registra por ser @Component.
 */
@Component
@Slf4j
public class V2__EsquemaHeredado extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws SQLException {
        migrar(context.getConnection());
    }

    static void migrar(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            if (!existeColumna(c, "productos", "image_content_type")) {
                st.execute("ALTER TABLE productos ADD COLUMN image_content_type VARCHAR(50)");
                log.info("Esquema heredado: agregada productos.image_content_type");
            }
            if (!existeColumna(c, "productos", "image_version")) {
                st.execute("ALTER TABLE productos ADD COLUMN image_version BIGINT");
                log.info("Esquema heredado: agregada productos.image_version");
            }
            if (existeColumna(c, "productos", "image")) {
                int copiadas = st.executeUpdate("""
                        INSERT INTO producto_imagenes (producto_id, datos)
                        SELECT p.id, p.image FROM productos p
                        WHERE p.image IS NOT NULL
                          AND NOT EXISTS (SELECT 1 FROM producto_imagenes i WHERE i.producto_id = p.id)
                        """);
                st.execute("ALTER TABLE productos DROP COLUMN image");
                log.info("Esquema heredado: {} fotos copiadas a producto_imagenes; eliminada productos.image", copiadas);
            }
        }
    }

    /** MySQL guarda los nombres en minúscula y H2 en mayúscula: se buscan ambas formas. */
    static boolean existeColumna(Connection c, String tabla, String columna) throws SQLException {
        DatabaseMetaData meta = c.getMetaData();
        for (String[] n : new String[][] { { tabla, columna }, { tabla.toUpperCase(), columna.toUpperCase() } }) {
            try (ResultSet rs = meta.getColumns(c.getCatalog(), null, n[0], n[1])) {
                if (rs.next()) {
                    return true;
                }
            }
        }
        return false;
    }
}
