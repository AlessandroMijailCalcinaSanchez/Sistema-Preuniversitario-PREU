# SIGE PreU Java 21 — 1.0 RC1

Candidata a lanzamiento institucional, no certificada para producción. Base R33 conservada. Java 21, Spring Boot, Maven y SQLite; no requiere Python.

## Actualización
1. Detener R33 y ejecutar RESPALDAR-DATOS-WINDOWS.cmd en R33. Verificar el respaldo.
2. Extraer RC1 en otra carpeta. Copiar toda la carpeta datos con el servidor detenido. Conservar R33 intacto.
3. Ejecutar VERIFICAR-LANZAMIENTO-WINDOWS.cmd. Requiere JDK 21 y acceso a Maven en la primera compilación. Si falla, no desplegar.
4. Ejecutar INICIAR-JAVA-WINDOWS.cmd y abrir http://127.0.0.1:8081.
5. Completar documentacion/ACEPTACION-LANZAMIENTO.md con datos ficticios en una instalación separada antes de usar datos reales.

Las cuentas nuevas o restablecidas deberán cambiar su contraseña al ingresar. Las cuentas existentes no se fuerzan retroactivamente. Se mantienen las reglas de longitud de 6 a 128 caracteres; para personal se recomiendan claves largas y únicas.

No abrir el puerto 8081 directamente a Internet. Para acceso remoto, configurar HTTPS y controles de red con un responsable técnico. La instalación predeterminada es local.
