#!/bin/sh
set -eu

# El servidor usa PREU_JAVA_PORT. En Railway debe coincidir con el puerto del servicio.
export PREU_JAVA_PORT="${PORT:-${PREU_JAVA_PORT:-8081}}"
export PREU_BIND_ADDRESS="${PREU_BIND_ADDRESS:-0.0.0.0}"
export PREU_HTTPS=1

mount="${RAILWAY_VOLUME_MOUNT_PATH:-}"
mount="${mount%/}"
if [ -z "${PREU_DATA_DIR:-}" ]; then
  if [ -z "$mount" ]; then
    PREU_DATA_DIR=/app/datos
  elif [ -f "$mount/preu.sqlite3" ] || [ "$mount" = /app/datos ]; then
    PREU_DATA_DIR="$mount"
  else
    PREU_DATA_DIR="$mount/datos"
  fi
fi
export PREU_DATA_DIR

if [ -n "${RAILWAY_SERVICE_ID:-}" ]; then
  if [ -z "$mount" ]; then
    echo "SIGE PreU: falta el volumen persistente de Railway. El almacenamiento del contenedor es temporal." >&2
  else
    case "$PREU_DATA_DIR" in
      "$mount"|"$mount/"*) ;;
      *) echo "SIGE PreU: PREU_DATA_DIR queda fuera del volumen. Verifica la ruta de datos original." >&2 ;;
    esac
  fi
fi
exec java -Djava.awt.headless=true -jar /app/sige.jar
