-- Esquema de catalogo-service tal como lo había creado Hibernate (ddl-auto=update) hasta la llegada de Flyway.
-- IF NOT EXISTS: en bases que ya existían (AWS, H2 local) no cambia nada; en una base vacía crea todo.
-- SQL compatible con MySQL 8 y con H2 en modo MySQL (perfil local por defecto).
CREATE TABLE IF NOT EXISTS productos (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    category           VARCHAR(30)  NOT NULL,
    color_hex          BIGINT       NOT NULL,
    created_at         DATETIME(6)  NOT NULL,
    description        VARCHAR(300) NOT NULL,
    eco_tag            VARCHAR(60)  NOT NULL,
    fabric_origin      VARCHAR(120) NOT NULL,
    image_content_type VARCHAR(50),
    image_version      BIGINT,
    kg_saved           DOUBLE       NOT NULL,
    liters_water       INT          NOT NULL,
    partner_comuna     VARCHAR(60)  NOT NULL,
    partner_id         BIGINT       NOT NULL,
    partner_name       VARCHAR(60)  NOT NULL,
    price              INT          NOT NULL,
    title              VARCHAR(60)  NOT NULL,
    PRIMARY KEY (id)
);

-- Fotos en su propia tabla (para que listar el catálogo no cargue los bytes). Hasta 5 MB.
CREATE TABLE IF NOT EXISTS producto_imagenes (
    producto_id BIGINT     NOT NULL,
    datos       MEDIUMBLOB NOT NULL,
    PRIMARY KEY (producto_id)
);
