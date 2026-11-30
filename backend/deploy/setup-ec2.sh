#!/usr/bin/env bash
# Prepara una EC2 Amazon Linux 2023 para Textil Circular. Idempotente: se puede ejecutar varias veces.
# Uso (en la EC2):  sudo bash setup-ec2.sh
set -euo pipefail

echo "== Paquetes: Java 21 (Corretto, sin interfaz gráfica) y cliente MySQL"
dnf install -y -q java-21-amazon-corretto-headless mariadb105

echo "== Usuario de sistema 'textil' (sin login) y carpetas"
id textil &>/dev/null || useradd --system --no-create-home --shell /sbin/nologin textil
install -d -o textil -g textil -m 755 /opt/textil
install -d -o root -g root -m 700 /etc/textil

echo "== Servicios systemd y límite de logs"
DIR="$(cd "$(dirname "$0")" && pwd)"
install -m 644 "$DIR"/systemd/textil-*.service /etc/systemd/system/
install -d /etc/systemd/journald.conf.d
install -m 644 "$DIR"/journald-textil.conf /etc/systemd/journald.conf.d/textil.conf
systemctl restart systemd-journald
systemctl daemon-reload
systemctl enable textil-usuarios textil-catalogo textil-gateway

# El gateway no necesita contraseñas: los servicios están en la misma máquina (localhost)
if [[ ! -f /etc/textil/gateway.env ]]; then
    printf '%s\n' 'USUARIOS_SERVICE_URL=http://localhost:8081' 'CATALOGO_SERVICE_URL=http://localhost:8082' \
        > /etc/textil/gateway.env
    chmod 600 /etc/textil/gateway.env
fi
# Perfil prod: solo /actuator/health queda público (sin él, /actuator/gateway muestra las rutas internas)
grep -q '^SPRING_PROFILES_ACTIVE=' /etc/textil/gateway.env || echo 'SPRING_PROFILES_ACTIVE=prod' >> /etc/textil/gateway.env

java -version 2>&1 | head -1
echo "Listo. Siguiente paso: sudo bash setup-db.sh <endpoint-rds>"
