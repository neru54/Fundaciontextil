#!/usr/bin/env bash
# Compila el backend, sube los JAR a la EC2, reinicia los servicios y verifica que respondan.
# Uso (desde backend/, en Git Bash):  bash deploy/deploy.sh <ip-ec2> <ruta-llave.pem> [--sin-build]
set -euo pipefail

HOST="${1:?Uso: bash deploy/deploy.sh <ip-ec2> <llave.pem> [--sin-build]}"
KEY="${2:?Falta la ruta de la llave .pem}"
SSH_OPTS=(-i "$KEY" -o StrictHostKeyChecking=accept-new -o ConnectTimeout=15)
DEST="ec2-user@$HOST"
cd "$(dirname "$0")/.."

if [[ "${3:-}" != "--sin-build" ]]; then
    echo "== Compilando (con tests)"
    mvn -q -B clean package
fi

echo "== Subiendo JAR"
scp "${SSH_OPTS[@]}" -q usuarios-service/target/usuarios-service-*.jar "$DEST:/tmp/usuarios.jar"
scp "${SSH_OPTS[@]}" -q catalogo-service/target/catalogo-service-*.jar "$DEST:/tmp/catalogo.jar"
scp "${SSH_OPTS[@]}" -q gateway-service/target/gateway-service-*.jar "$DEST:/tmp/gateway.jar"

echo "== Instalando y reiniciando (usuarios -> catálogo -> gateway)"
ssh "${SSH_OPTS[@]}" "$DEST" 'sudo bash -s' <<'REMOTO'
set -euo pipefail
for s in usuarios catalogo gateway; do
    install -o textil -g textil -m 644 /tmp/$s.jar /opt/textil/$s.jar && rm -f /tmp/$s.jar
done
esperar() {  # $1 = puerto
    for _ in $(seq 1 45); do
        curl -fs "http://localhost:$1/actuator/health" | grep -q '"UP"' && { echo "  :$1 UP"; return 0; }
        sleep 2
    done
    echo "  :$1 NO respondió. Últimos logs:"; journalctl -u "$2" -n 30 --no-pager; return 1
}
systemctl restart textil-usuarios; esperar 8081 textil-usuarios
systemctl restart textil-catalogo; esperar 8082 textil-catalogo
systemctl restart textil-gateway;  esperar 8080 textil-gateway
REMOTO

echo "== Prueba desde internet"
curl -fsS --max-time 10 "http://$HOST:8080/api/productos/categorias" && echo
echo "Despliegue OK: http://$HOST:8080/"
