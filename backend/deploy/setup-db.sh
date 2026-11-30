#!/usr/bin/env bash
# Crea en RDS las bases y los usuarios de cada microservicio, y escribe /etc/textil/*.env.
# Las contraseñas de los servicios se GENERAN aquí, en la EC2, y nunca salen de ella.
# La contraseña maestra de RDS se pide por teclado (no queda en el historial ni en archivos).
#
# Uso (en la EC2, de forma interactiva):  sudo bash setup-db.sh <endpoint-rds> [usuario-maestro]
# Se puede volver a ejecutar: rota las contraseñas de los servicios (luego reiniciar los servicios).
set -euo pipefail

ENDPOINT="${1:?Uso: sudo bash setup-db.sh <endpoint-rds> [usuario-maestro]}"
MASTER_USER="${2:-admin}"
# Datos de ejemplo (cuenta demo valentina@textilcircular.cl). Para producción real: SEED_DEMO_DATA=false
SEED_DEMO_DATA="${SEED_DEMO_DATA:-true}"

read -rsp "Contraseña maestra de RDS ($MASTER_USER): " MASTER_PWD; echo
export MYSQL_PWD="$MASTER_PWD"
mysql_rds() { mysql --host="$ENDPOINT" --user="$MASTER_USER" --ssl --connect-timeout=10 "$@"; }

echo "== Probando conexión con RDS"
mysql_rds -e "SELECT VERSION();" >/dev/null || { echo "No se pudo conectar (¿contraseña o security group?)"; exit 1; }

# Alfanuméricas: evitan problemas de escape en SQL y en archivos .env
gen_pwd() { openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | head -c 32; }
PWD_USUARIOS="$(gen_pwd)"
PWD_CATALOGO="$(gen_pwd)"
# Secreto JWT compartido por usuarios y catálogo. Se conserva si ya existe, para no cerrar las sesiones abiertas.
JWT_SECRET="$(grep -hs '^JWT_SECRET=' /etc/textil/usuarios.env | cut -d= -f2- || true)"
[[ ${#JWT_SECRET} -ge 32 ]] || JWT_SECRET="$(openssl rand -base64 96 | tr -dc 'A-Za-z0-9' | head -c 64)"

echo "== Creando bases y usuarios (cada servicio con su base y su usuario, sin acceso a la del otro)"
mysql_rds <<SQL
CREATE DATABASE IF NOT EXISTS textil_usuarios CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS textil_catalogo CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'usuarios_app'@'%' IDENTIFIED BY '$PWD_USUARIOS';
CREATE USER IF NOT EXISTS 'catalogo_app'@'%' IDENTIFIED BY '$PWD_CATALOGO';
ALTER USER 'usuarios_app'@'%' IDENTIFIED BY '$PWD_USUARIOS';
ALTER USER 'catalogo_app'@'%' IDENTIFIED BY '$PWD_CATALOGO';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON textil_usuarios.* TO 'usuarios_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON textil_catalogo.* TO 'catalogo_app'@'%';
FLUSH PRIVILEGES;
SQL
unset MYSQL_PWD MASTER_PWD

PARAMS="sslMode=REQUIRED&connectionTimeZone=America/Santiago"
umask 077
cat > /etc/textil/usuarios.env <<EOF
SPRING_PROFILES_ACTIVE=prod
SERVER_ADDRESS=127.0.0.1
DB_URL=jdbc:mysql://$ENDPOINT:3306/textil_usuarios?$PARAMS
DB_USERNAME=usuarios_app
DB_PASSWORD=$PWD_USUARIOS
JWT_SECRET=$JWT_SECRET
CATALOGO_SERVICE_URL=http://localhost:8082
SEED_DEMO_DATA=$SEED_DEMO_DATA
EOF
cat > /etc/textil/catalogo.env <<EOF
SPRING_PROFILES_ACTIVE=prod
SERVER_ADDRESS=127.0.0.1
DB_URL=jdbc:mysql://$ENDPOINT:3306/textil_catalogo?$PARAMS
DB_USERNAME=catalogo_app
DB_PASSWORD=$PWD_CATALOGO
USUARIOS_SERVICE_URL=http://localhost:8081
JWT_SECRET=$JWT_SECRET
SEED_DEMO_DATA=$SEED_DEMO_DATA
EOF
chmod 600 /etc/textil/usuarios.env /etc/textil/catalogo.env
echo "Listo: /etc/textil/usuarios.env y catalogo.env creados (permisos 600)."
echo "Si los servicios ya estaban corriendo: sudo systemctl restart textil-usuarios textil-catalogo"
