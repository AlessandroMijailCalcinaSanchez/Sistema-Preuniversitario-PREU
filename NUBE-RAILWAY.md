# SIGE PreU RC11 en Railway

El sistema usa Java 21, SQLite y una sola réplica. El volumen lo proporciona Railway. Actualizar GitHub por sí solo no lo crea ni migra información de un contenedor anterior.

## Antes de desplegar

1. En el servicio de la academia confirma el entorno, la rama y el volumen. Si ya tienes datos, conserva una copia privada y verificada fuera del servicio **antes de cambiar cualquier variable o montaje**. Detén las altas y los pagos durante la migración. Si el disco es temporal, el primer reinicio puede descartarlo junto con sus copias internas.
2. Si ya existe un volumen, conserva la ruta original. Comprueba dónde están `preu.sqlite3`, `qr-signing.key` y los archivos de la academia. No crees una segunda instalación para resolver un fallo de acceso. Las instalaciones anteriores que tienen la base directamente en el volumen pueden seguir usando esa ruta. En ese caso los nuevos respaldos quedan en `.sige-respaldos` dentro del volumen. Rescata aparte los antiguos si estaban fuera.
3. Si tienes que migrar datos de un disco temporal, usa una copia consistente de la instalación anterior. Con el servidor anterior aún activo, el administrador puede crear una en **Respaldos**. Extrae la carpeta completa del servidor por un canal privado antes de reemplazarlo. Si no hay forma de extraerla, detén el cambio. Verifica y restaura primero en una carpeta aislada con el asistente de Java. Lleva esa carpeta restaurada completa al volumen con la aplicación detenida. Una base sin su clave QR o sin sus archivos no es una migración completa.
4. Para una instalación vacía, añade un volumen al servicio y móntalo en `/app/persistencia`. Revisa la capacidad y la tarifa de tu plan. Deja que Railway defina las variables de montaje. No las simules manualmente.

## Variables para una instalación nueva

| Variable | Valor |
|---|---|
| PREU_DATA_DIR | /app/persistencia/datos |
| PREU_INIT_VOLUME | 1 solo para inicializar un volumen vacío en RC11 |
| PREU_SETUP_TOKEN | Clave privada de instalación de 64 caracteres hexadecimales |
| PORT | Conserva el puerto actual. Para un servicio nuevo puedes elegir 8081. |

Genera el valor privado con `openssl rand -hex 32` en tu equipo. Configúralo solo en Railway. El contenedor ya activa HTTPS para las sesiones y escucha en todas las interfaces. Los respaldos automáticos están activos por defecto.

Si se agregó el volumen con RC8 y ya se creó la base junto a la clave QR, RC11 reconoce esa instalación. No necesita el permiso de inicialización. La variable de inicialización nunca autoriza sobrescribir una base ni reinicializar un volumen marcado.

## Publicación y comprobación

1. Comprueba que la fuente sea [Sistema-Preuniversitario-PREU](https://github.com/AlessandroMijailCalcinaSanchez/Sistema-Preuniversitario-PREU) y que corresponda a la versión que vas a publicar. La raíz incluye el Dockerfile y railway.toml. Mantén una sola réplica. Al actualizar la rama conectada, Railway puede empezar el despliegue automáticamente.
2. Revisa los registros y abre `/api/health`. Debes obtener `"ok":true` y `"version":"1.0.0-RC11"`. Conserva el puerto y el dominio de la instalación.
3. En una instalación nueva pulsa **Ingresar** y crea el administrador. Si esperabas cuentas existentes y aparece el alta inicial, detente y revisa el volumen.
4. Comprueba **Administrador → Respaldos → Volumen conectado** y crea una copia manual. Verifícala. Guarda también una copia externa en almacenamiento privado.
5. Tras el alta, retira las variables temporales PREU_INIT_VOLUME y PREU_SETUP_TOKEN. Conserva PREU_DATA_DIR. Tras el nuevo despliegue vuelve a iniciar sesión, revisa la misma copia, verifica un carné y comprueba fotos y matrículas. Esta es la prueba de continuidad en tu instalación.
6. Si se bloquea el arranque, revisa los registros, el montaje y la ruta del despliegue anterior. La marca oculta `.sige-datos-v1` identifica la carpeta elegida. No la borres para forzar un arranque. Si falta la base o la clave original, restaura una copia íntegra con el servicio detenido. No mezcles archivos de instalaciones distintas.

[Guía de respaldos](documentacion/CAMBIOS-RC9.md) · [Volúmenes](https://docs.railway.com/volumes) · [Tarifas](https://docs.railway.com/pricing/plans)
