-- Esquema de usuarios-service tal como lo había creado Hibernate (ddl-auto=update) hasta la llegada de Flyway.
-- IF NOT EXISTS: en bases que ya existían (AWS, H2 local) no cambia nada; en una base vacía crea todo.
-- SQL compatible con MySQL 8 y con H2 en modo MySQL (perfil local por defecto).
CREATE TABLE IF NOT EXISTS usuarios (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    comuna        VARCHAR(60)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    email         VARCHAR(120) NOT NULL,
    name          VARCHAR(60)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    phone         VARCHAR(15)  NOT NULL,
    rut           VARCHAR(12)  NOT NULL,
    workshop_name VARCHAR(80)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_usuarios_email UNIQUE (email),
    CONSTRAINT uk_usuarios_rut UNIQUE (rut)
);
