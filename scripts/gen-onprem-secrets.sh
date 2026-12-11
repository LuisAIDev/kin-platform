#!/usr/bin/env bash
# ============================================================
# gen-onprem-secrets.sh — Genera .env.onprem para una instalacion
# on-premise de KIN a partir de .env.onprem.example.
#
# Uso:
#   ./scripts/gen-onprem-secrets.sh [host] [admin_email]
#   ./scripts/gen-onprem-secrets.sh kin.hospital.local admin@hospital.local
#
# Fuerza la regeneracion (sobrescribe .env.onprem):
#   KIN_FORCE=1 ./scripts/gen-onprem-secrets.sh
#
# Requiere: openssl.
# Nunca imprime los secretos en pantalla: quedan en .env.onprem.
# ============================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(dirname "$SCRIPT_DIR")"
TEMPLATE="$ROOT_DIR/.env.onprem.example"
OUTPUT="$ROOT_DIR/.env.onprem"

PUBLIC_HOST="${1:-kin.hospital.local}"
ADMIN_EMAIL="${2:-admin@hospital.local}"

if ! command -v openssl >/dev/null 2>&1; then
    echo "ERROR: openssl no esta instalado." >&2
    exit 1
fi
if [[ ! -f "$TEMPLATE" ]]; then
    echo "ERROR: no existe la plantilla $TEMPLATE" >&2
    exit 1
fi
if [[ -f "$OUTPUT" && "${KIN_FORCE:-0}" != "1" ]]; then
    echo "ERROR: $OUTPUT ya existe. Usa KIN_FORCE=1 para sobrescribirlo." >&2
    exit 1
fi

# Secretos (una sola linea, sin saltos).
POSTGRES_PASSWORD="$(openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | head -c 40)"
JWT_SECRET="$(openssl rand -base64 64 | tr -d '\n')"
CRYPTO_SECRET="$(openssl rand -base64 48 | tr -d '\n')"
ADMIN_PASSWORD="Kin-$(openssl rand -hex 10)!Aa1"

umask 077
sed \
    -e "s|__POSTGRES_PASSWORD__|${POSTGRES_PASSWORD}|g" \
    -e "s|__JWT_SECRET__|${JWT_SECRET}|g" \
    -e "s|__TELEMEDICINE_CRYPTO_SECRET__|${CRYPTO_SECRET}|g" \
    -e "s|__ADMIN_INITIAL_PASSWORD__|${ADMIN_PASSWORD}|g" \
    -e "s|^KIN_PUBLIC_HOST=.*$|KIN_PUBLIC_HOST=${PUBLIC_HOST}|" \
    -e "s|^KIN_PUBLIC_URL=.*$|KIN_PUBLIC_URL=https://${PUBLIC_HOST}|" \
    -e "s|^KIN_ADMIN_EMAIL=.*$|KIN_ADMIN_EMAIL=${ADMIN_EMAIL}|" \
    -e "s|^KIN_TLS_EMAIL=.*$|KIN_TLS_EMAIL=${ADMIN_EMAIL}|" \
    "$TEMPLATE" > "$OUTPUT"
chmod 600 "$OUTPUT"

if grep -qE '__[A-Z0-9_]+__' "$OUTPUT"; then
    echo "ADVERTENCIA: quedaron placeholders sin resolver en $OUTPUT" >&2
fi
if [[ ! -f "$ROOT_DIR/config/license.key" ]]; then
    echo "ADVERTENCIA: no existe config/license.key. Copia la licencia del hospital antes de arrancar." >&2
fi

echo
echo "OK: $OUTPUT generado (permisos 600)."
echo "Revisa antes de arrancar:"
echo "  - KIN_PUBLIC_HOST / KIN_PUBLIC_URL / KIN_TLS_EMAIL"
echo "  - KIN_ADMIN_EMAIL y KIN_ADMIN_INITIAL_PASSWORD (contrasena temporal)"
echo "  - APP_MAIL_* si el hospital usa correo saliente"
echo
echo "Arranque:"
echo "  docker compose --env-file .env.onprem -f docker-compose.onpremise.yml up -d --build"
