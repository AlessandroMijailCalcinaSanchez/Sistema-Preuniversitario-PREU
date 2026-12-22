# SIGE PreU · Java 21 · RC11

Sistema de gestión de la Academia Preuniversitaria PreU para Puno y Juliaca. Incluye portada, gestión de ciclos y matrículas, asistencia QR, pagos, biblioteca y simulacros.

- [Matrícula por pasos y seguimiento de documentos en la RC11](documentacion/CAMBIOS-RC11.md)
- [Cómo usar el centro de mando de la RC10](documentacion/CAMBIOS-RC10.md)
- [Protección de datos y recuperación en RC9](documentacion/CAMBIOS-RC9.md)
- [Guía de publicación en Railway](NUBE-RAILWAY.md)
- [Instalación en Windows](LEEME_PRIMERO.md)
- [Colores, tema automático y tamaño de lectura en la RC8](documentacion/CAMBIOS-RC8.md)
- [Navegación por dispositivo y por rol en la RC7](documentacion/CAMBIOS-RC7.md)

## Desarrollo

Usa JDK 21 y Maven 3.9. Desde la raíz ejecuta `mvn clean verify` y después `java -jar target/sige-preu-java-1.0.0-RC11.jar`. Abre [la aplicación local](http://127.0.0.1:8081/). En Windows puedes ejecutar `INICIAR-JAVA-WINDOWS.cmd` con JDK 21 y conexión para la primera compilación.

## Despliegue

El contenedor compila las fuentes, ejecuta las pruebas de Maven y sirve la aplicación. Railway consulta `/api/health`. Utiliza una réplica y un volumen para SQLite y los archivos de la academia. Revisa la guía antes de publicar los primeros datos. Los archivos de datos y las claves privadas no forman parte del repositorio.
