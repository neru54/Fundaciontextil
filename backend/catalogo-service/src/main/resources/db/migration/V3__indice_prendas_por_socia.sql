-- "Mi Taller" y el borrado de las prendas de una socia filtran por partner_id: sin índice, recorren toda la tabla.
-- (MySQL no admite CREATE INDEX IF NOT EXISTS: Flyway garantiza que este script corre una sola vez por base.)
CREATE INDEX idx_productos_partner_id ON productos (partner_id);
