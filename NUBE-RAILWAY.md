# Publicar SIGE PreU RC6 en Railway

## Si el servicio ya existe

1. En [Railway](https://railway.com/dashboard), abre el servicio de la academia y revisa **Settings → Source**. El repositorio debe ser [Sistema-Preuniversitario-PREU](https://github.com/AlessandroMijailCalcinaSanchez/Sistema-Preuniversitario-PREU) y la rama de esta entrega es `main`. Si aparece otro origen o una rama distinta, comprueba primero que estés en el proyecto correcto.
2. Antes de actualizar, verifica la copia de seguridad del volumen, su ruta y el valor de `PREU_DATA_DIR`. Mantén los valores que usa la instalación actual. Una ruta vacía puede hacer que el sistema parezca recién instalado. Si nunca hubo volumen y hay datos importantes, exporta esos datos antes de volver a desplegar.
3. El código se compila desde la raíz con el Dockerfile. Conserva una réplica para SQLite. Si el servicio ya tiene el despliegue automático habilitado para esa rama, al actualizar GitHub empezará la compilación. Revisa **Deployments** y los registros de compilación.
4. Conserva tu dominio. El puerto al que apunta debe coincidir con `PORT`. Si usabas el puerto fijo 8081, conserva `PORT=8081`. La aplicación usa el puerto de Railway y acepta conexiones en 0.0.0.0.
5. Verifica la versión y tus registros siguiendo la última sección. Para actualizar una instalación que tiene administrador, no necesitas crear otro ni generar una nueva clave de instalación.

## Si es la primera vez

1. En [Railway](https://railway.com/dashboard), entra en **New Project → Deploy from GitHub repo**. Concede acceso al repositorio de la academia y elige **Sistema-Preuniversitario-PREU**. Selecciona la rama `main` y la raíz del repositorio. Railway leerá `Dockerfile` y `railway.toml`.
2. Añade un volumen al servicio web. Para una instalación nueva, móntalo en `/app/persistencia`. La carpeta de datos y la de respaldos quedarán dentro de ese volumen. Evita el alta del administrador hasta que esté montado.
3. En **Variables** configura las siguientes opciones para esta instalación nueva.

| Variable | Valor |
|---|---|
| PREU_DATA_DIR | /app/persistencia/datos |
| PORT | 8081 |
| PREU_SETUP_TOKEN | Una clave de instalación privada de 64 dígitos hexadecimales |

El contenedor ya activa `PREU_HTTPS=1` y escucha en `0.0.0.0`. Al ejecutar localmente con Java se mantienen los ajustes de escritorio.

4. Para crear la clave, abre Git Bash en tu computadora y ejecuta `openssl rand -hex 32`. Pega el resultado en la variable privada de Railway. Evita guardarlo en commits, capturas o chats.
5. Aplica los cambios y espera a que termine el despliegue. En **Settings → Networking → Public Networking** genera un dominio para el puerto 8081. Si ya tienes un dominio configurado, utiliza el existente.
6. Abre el dominio con HTTPS, pulsa **Ingresar** y crea el primer administrador con la clave de instalación. Elimina únicamente la variable `PREU_SETUP_TOKEN` de Railway tras el alta y aplica el cambio. Confirma que puedes iniciar sesión de nuevo.

## Verificación

- Abre el dominio con la ruta `/api/health`. El resultado debe indicar `"ok":true` y `"version":"1.0.0-RC6"`. El control HTTP se ejecuta durante el despliegue.
- Revisa la portada, el acceso, el padrón, las fotos y un carné. Si había cuentas y ahora pide el alta inicial, revisa el volumen y la ruta antes de crear cuentas o escribir datos.
- Guarda una copia externa de los respaldos. En instalaciones antiguas con el volumen montado directamente en `/app/datos`, el directorio hermano `/app/respaldos` queda fuera de ese volumen.
- GitHub lleva los archivos de la aplicación. La base, documentos, fotos privadas, claves y copias locales se mantienen fuera del repositorio. Para migrar una base local se necesita una operación aparte que incluya la clave QR original.

[Volúmenes de Railway](https://docs.railway.com/volumes) · [Despliegues desde GitHub](https://docs.railway.com/deployments/github-autodeploys) · [Control de estado](https://docs.railway.com/deployments/healthchecks)
