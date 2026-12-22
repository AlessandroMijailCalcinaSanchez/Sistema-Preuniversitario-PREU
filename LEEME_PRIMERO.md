# Academia PreU | SIGE Java 21 · 1.0 RC11

La edición para GitHub contiene el código fuente y la guía de los cinco roles. Al iniciar desde el repositorio se genera el ejecutable con Maven. Funciona con Java 21, Spring Boot y SQLite.

Consulta la [guía de matrícula y seguimiento](documentacion/CAMBIOS-RC11.md) para registrar un estudiante y completar los documentos pendientes.

Consulta la [guía del centro de mando](documentacion/CAMBIOS-RC10.md) para conocer los filtros y las alertas.

Consulta [Protección de datos y recuperación](documentacion/CAMBIOS-RC9.md) antes de trasladar tu instalación.

En la RC8 puedes [cambiar el tema y el tamaño del texto](documentacion/CAMBIOS-RC8.md) desde el botón de medio círculo.

Consulta [la guía de navegación](documentacion/CAMBIOS-RC7.md) para ver los accesos rápidos. Abre **documentacion/Guia-PreU-RC6.html** en tu navegador para buscar una función o ver ejemplos de los tres carnés. Puedes consultarla sin conexión y sin iniciar el servidor.

## Para iniciar en Windows

1. Extrae el ZIP completo en una carpeta nueva, por ejemplo `C:\PreU\RC11`.
2. Comprueba tu instalación con `COMPROBAR-JDK21-WINDOWS.cmd`. El lanzador de Windows utiliza el JDK 21 completo.
3. Ejecuta `INICIAR-JAVA-WINDOWS.cmd`. Mantén abierta la consola mientras usas el sistema.
4. Abre [la portada local](http://127.0.0.1:8081/) en el mismo equipo.
5. Pulsa **Ingresar**. En una instalación vacía, el responsable de la academia crea el primer administrador. En una instalación que ya tiene cuentas se muestra el inicio de sesión.

Si ya compilaste el JAR puedes iniciar sin descargar dependencias. Si cambias el código, vuelve a compilar con `COMPILAR-JAVA-WINDOWS.cmd`. El equipo necesitará conexión para descargar Maven y las dependencias la primera vez. Para ejecutar las pruebas del proyecto, utiliza `VERIFICAR-LANZAMIENTO-WINDOWS.cmd`.

Desde una terminal situada en la raíz del proyecto también puedes ejecutar

```sh
java -jar target/sige-preu-java-1.0.0-RC11.jar
```

## Si ya usas la academia en otra instalación

1. Conserva la versión anterior. Detén su servidor y crea un respaldo con `RESPALDAR-DATOS-WINDOWS.cmd`. Compruébalo con `VERIFICAR-RESPALDO-WINDOWS.cmd`.
2. Antes de iniciar la nueva versión, copia **toda** la carpeta `datos` de la instalación de trabajo a la nueva carpeta del proyecto. Incluye la base, la clave de firma QR y los archivos institucionales. Si tienes una ruta personalizada, verifica la variable `PREU_DATA_DIR`.
3. Inicia RC11 y comprueba las cuentas, los registros y la configuración de las dos sedes. Si aparece la creación del administrador cuando esperabas tus cuentas, detén el servidor y revisa la ruta de datos antes de continuar.

La distribución limpia no contiene la base local, claves, respaldos ni el historial de Git de la entrega anterior. En una instalación nueva se crean la base y una clave QR propia.

## Qué revisar en la portada

- En **Programas**, abre la ficha de una modalidad. Cambia la sede y el grado o área. Usa **Imprimir / PDF** para guardar el resumen desde la ventana de impresión.
- En **Carreras**, busca una carrera. Al seleccionarla se abre la ficha preuniversitaria vinculada al área de preparación.
- En **Matrícula**, elige el motivo de consulta. WhatsApp abre un borrador dirigido al número de la sede. El visitante decide si lo envía.
- En **Sedes**, comprueba las direcciones y los teléfonos antes de difundir la portada. Las fotografías de referencia pueden sustituirse por fotos de las oficinas.

En **Administración → Portada**, cada una de las cinco modalidades tiene su propia imagen. Revisa la vista previa y pulsa **Publicar**. El cambio es común a ambas sedes. La opción **Restaurar original** vuelve a la imagen incluida en el programa.

## Primeros pasos con los nuevos menús

- **Ciclos académicos** permite elegir un inicio y un cierre por grupo. Primaria, Secundaria y COAR comparten el primer cierre. Preuniversitario y Dirimencia comparten el segundo. Si falta un grupo, el formulario omite su fecha. En los ciclos nuevos, el primer vencimiento coincide con la fecha de inicio.
- **Usuarios y accesos → Consultar → Editar carné** permite al administrador registrar el nombre y la foto de docentes y auxiliares. Para estudiantes, usa la fotografía del expediente. Los nombres del personal sin perfil usan el registro docente o el nombre de usuario como referencia.
- **Gestión de simulacros** permite anunciar la fecha al salón antes de publicar notas. Cada estudiante puede consultarla en **Calendario de exámenes**.
- **Pagos a docentes** registra pagos efectuados por la academia. No ejecuta transferencias. **Becas** permite corregir el descuento de la primera mensualidad antes de recibir abonos mensuales.
- **Respaldos** crea y verifica copias dentro de la carpeta de respaldos del servidor. Para restaurar con Windows, detén el servidor y usa **RESTAURAR-DATOS-WINDOWS.cmd**.


## Antes del uso institucional

Verifica tarifas, turnos, condiciones de los programas y requisitos con cada sede. Mantén la aplicación local mientras completes las pruebas de aceptación. La guía de despliegue y el acta se encuentran en `NUBE-RAILWAY.md` y `documentacion/ACEPTACION-LANZAMIENTO.md`.
