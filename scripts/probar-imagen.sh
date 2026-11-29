#!/usr/bin/env bash
# Prueba la IMAGEN de galos-auth-service como en producción, en el Codespace (fase 2).
#
#   bash scripts/probar-imagen.sh              # construye la imagen desde este código y la prueba
#   bash scripts/probar-imagen.sh ghcr         # usa la imagen publicada en GHCR (la de main)
#   bash scripts/probar-imagen.sh parar        # para y borra todo lo que creó
#
# Qué levanta (todo de laboratorio, en una red de Docker propia):
#   - pg-galos:     PostgreSQL 18.7, usuario/contraseña de PRUEBA (auth / solo-prueba)
#   - galos-auth:   el servicio, desde la IMAGEN, en el puerto 8082 del Codespace
#   - una llave de firma de prueba en /tmp/galos-llaves (fuera de git)
# Como la imagen es de producción, NO trae datos de laboratorio: este script los carga con psql
# desde el V1000, igual que en un entorno real los datos se dan de alta aparte.
set -euo pipefail
cd "$(dirname "$0")/.."

RED=galos-red; PG=pg-galos; APP=galos-auth; PUERTO=8082; LLAVES=/tmp/galos-llaves

parar() { docker rm -f "$APP" "$PG" >/dev/null 2>&1 || true; docker network rm "$RED" >/dev/null 2>&1 || true; }
if [ "${1:-}" = "parar" ]; then parar; echo "Parado y borrado."; exit 0; fi

# 1. La imagen: construida aquí, o la publicada en GHCR.
if [ "${1:-}" = "ghcr" ]; then
  IMAGEN=ghcr.io/galos-ft/galos-auth-service:$(./mvnw -B -ntp -q help:evaluate -Dexpression=project.version -DforceStdout)
  docker pull -q "$IMAGEN"
else
  IMAGEN=galos-auth-service:local
  echo "▶ Construyendo la imagen (la primera vez tarda unos minutos)…"
  docker build -q -t "$IMAGEN" . >/dev/null
fi
echo "▶ Imagen: $IMAGEN"

# 2. Red, base y llave.
parar
docker network create "$RED" >/dev/null
docker run -d --name "$PG" --network "$RED" -e POSTGRES_USER=auth -e POSTGRES_PASSWORD=solo-prueba -e POSTGRES_DB=auth postgres:18.7 >/dev/null
until docker exec "$PG" pg_isready -U auth >/dev/null 2>&1; do sleep 1; done
mkdir -p "$LLAVES"; [ -f "$LLAVES/firma.pem" ] || openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$LLAVES/firma.pem" 2>/dev/null
# El usuario 185 del contenedor necesita ENTRAR en la carpeta (x) y LEER la llave (r). Sin esto: AccessDeniedException.
chmod 755 "$LLAVES"; chmod 644 "$LLAVES/firma.pem"

# 3. El servicio, con la configuración de producción por variables de entorno (12-factor).
docker run -d --name "$APP" --network "$RED" -p "$PUERTO:8080" \
  -e QUARKUS_DATASOURCE_JDBC_URL="jdbc:postgresql://$PG:5432/auth" \
  -e QUARKUS_DATASOURCE_USERNAME=auth -e QUARKUS_DATASOURCE_PASSWORD=solo-prueba \
  -e GALOS_TOKEN_LLAVE_PRIVADA=/llaves/firma.pem -v "$LLAVES:/llaves:ro" \
  "$IMAGEN" >/dev/null
echo "▶ Esperando a que el servicio esté listo…"
for i in $(seq 1 60); do curl -s -o /dev/null "localhost:$PUERTO/q/health/ready" && break; sleep 1; done

# 4. Datos de laboratorio (las tablas ya las creó Flyway al arrancar el servicio).
docker exec -i "$PG" psql -q -U auth -d auth < src/main/resources/db/laboratorio/V1000__datos_de_laboratorio.sql

# 5. Resumen.
echo
echo "✅ Listo en el puerto $PUERTO del Codespace"
echo "   usuario en el contenedor: $(docker exec "$APP" id -un) ($(docker exec "$APP" id -u))"
echo "   versión (/q/info):       $(curl -s "localhost:$PUERTO/q/info" | tr -d ' \n' | grep -oE '"build":\{[^}]*' | grep -oE '"version":"[^"]+"')"
echo "   salud (ready):           $(curl -s -o /dev/null -w '%{http_code}' "localhost:$PUERTO/q/health/ready")"
echo
echo "En tu PC (cmd):  gh codespace ports forward 8082:8082 -c <nombre-del-codespace>"
echo "En Postman:      la colección de la fase 1, con la variable baseUrl = http://localhost:8082"
echo "Al terminar:     bash scripts/probar-imagen.sh parar"
