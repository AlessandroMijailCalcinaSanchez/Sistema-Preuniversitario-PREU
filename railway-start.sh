#!/bin/sh
set -eu
umask 077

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

# VolumeStorage verifica el montaje real antes de abrir SQLite.
exec java -Djava.awt.headless=true -jar /app/sige.jar
