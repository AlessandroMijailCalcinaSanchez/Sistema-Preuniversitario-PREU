# RC5 · Orientación y matrícula

El ZIP recibido llevaba RC1 en el nombre. La versión activa en Maven, el lanzador y Docker era RC4. RC5 unifica las referencias de versión y conserva el esquema de datos y las funciones institucionales.

## Cambios

- La navegación separa los programas y la matrícula del acceso para usuarios registrados.
- Las fichas reúnen destinatarios, área o grado, cursos, actividades, tarifas, horarios, clases publicadas y requisitos. La guía por objetivo ayuda a elegir entre los cinco programas.
- El buscador admite términos sin tildes, combina universidad y área, y traslada la carrera elegida al plan. La fuente es el catálogo incluido, con 262 registros distribuidos entre ocho universidades.
- La portada permite preparar una consulta sobre fechas, vacantes, turnos, becas o requisitos. La consulta no crea una matrícula ni almacena datos personales.
- Las fotos principales usan versiones WebP de los recursos originales. El carrusel se inicia a petición del visitante y admite botones, teclado y gestos. El administrador conserva la publicación de fotos y video.
- Las fuentes DM Sans y Montserrat se sirven localmente con sus licencias en `src/main/resources/static/fuentes`.

## Datos y mantenimiento

Los cursos y los precios de referencia proceden de `catalog.js`. El servidor puede sustituir las tarifas por sede. Los bloques de horario usan las mismas plantillas que el módulo académico. Las clases que la academia publica se muestran por separado.

Los textos y controles de la portada están en `index.html`, `admision.js` y `admision.css`. Los contactos se cargan con `sedes.js` y la galería con `carousel.js`. El proyecto utiliza los servicios públicos que ya existían. No se agregaron servicios externos ni formularios de preinscripción.

## Comprobaciones de esta entrega

- Compilación directa de las fuentes principales con Java 21 y las bibliotecas de la entrega original. Pruebas independientes de permisos y contraseñas.
- Arranque del JAR en una carpeta temporal, verificación de recursos, creación de administrador ficticio, sesión, panel general, actualización de tarifa y plantilla de una sede y cierre de sesión.
- Pruebas de lógica JavaScript con un modelo de documento simulado. Incluyen la selección, el filtrado, los destinos de WhatsApp y la preparación de la ficha imprimible.

Queda pendiente la revisión visual en navegadores reales de escritorio y móvil, la impresión desde el navegador, los lanzadores de Windows y la suite completa de Maven. El paquete es una versión candidata de uso local.
