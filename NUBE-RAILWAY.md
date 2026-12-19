# SIGE PreU 1.0 RC2 — Railway

1. Conserva el repositorio Git existente. Copia los archivos de esta entrega sobre él, sin reemplazar .git ni datos locales. Revisa git status y git diff --cached antes de publicar.
2. En Railway configura un volumen persistente. Si ya existe información remota, respáldala antes de cambiar rutas. Para una instalación nueva se recomienda montar /app/persistencia y usar PREU_DATA_DIR=/app/persistencia/datos (así los respaldos hermanos también quedan en el volumen). Si ya montaste /app/datos, puedes conservarlo con PREU_DATA_DIR=/app/datos; los respaldos hermanos no serán persistentes.
3. Variables: PREU_BIND_ADDRESS=0.0.0.0, PREU_JAVA_PORT=8081, PORT=8081, PREU_HTTPS=1, PREU_DATA_DIR según el volumen. Una sola réplica. Dominio HTTPS con puerto destino 8081.
4. Genera una clave aleatoria de 32 bytes en Git Bash: openssl rand -hex 32. Guarda el resultado en PREU_SETUP_TOKEN en Railway, nunca en GitHub. Aplica los cambios.
5. Abre el dominio HTTPS, pulsa Ingresar al sistema y crea el administrador con la clave de instalación. No se importan cuentas locales. Tras crear la cuenta, elimina PREU_SETUP_TOKEN de Railway y aplica los cambios. Verifica que la cuenta siga funcionando tras reiniciar.
6. No uses datos reales hasta verificar permisos, respaldos externos, restauración y autorización institucional. El Dockerfile ejecuta Maven verify antes de empaquetar. Esta entrega no ha sido compilada integralmente en el entorno de edición.
