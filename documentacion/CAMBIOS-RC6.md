# SIGE PreU 1.0 RC6

La guía local contiene el detalle de cada menú. Los registros y las claves usados durante las pruebas se generaron en instalaciones temporales. El ZIP se distribuye sin bases de datos ni credenciales de acceso.

## Validación de la entrega

- Compilación de las fuentes con el compilador de Java 21 y ejecución de las 39 comprobaciones autónomas de contratos y contraseñas. Se reutilizaron las dependencias de Spring Boot de la distribución anterior. Se compararon los recursos y las clases del JAR con los archivos de compilación.
- Instalación limpia desde un ZIP extraído, creación del administrador y prueba HTTP de las funciones nuevas con cuentas ficticias de los cinco roles en Puno y Juliaca. Se verificaron la separación por sede, grupo y titular, los cambios de fechas, la reversión ante errores, las becas, los abonos, los registros de pago docente, las fotos, el calendario y el respaldo manual en funcionamiento.
- Se leyó cada PNG de carné con ZXing y se comparó el contenido con el del QR correspondiente. Las muestras de la guía pertenecen a una instalación temporal.
- Se inició RC5 en una carpeta temporal y luego RC6 con los mismos datos. Se verificó que permanecieran la cuenta, la clave de firma y los ciclos de prueba.
- Comprobación de los recursos, la sintaxis JavaScript y la navegación simulada con Node, incluida la portada y 21 vistas por rol. Los datos de los ejemplos son ficticios.

## Pendiente en el equipo de destino

Probar los lanzadores .cmd en Windows, Maven clean verify, la cámara, la impresión física y la presentación en los navegadores y celulares de las sedes. El acta de aceptación contiene pruebas adicionales para una implantación institucional. Las notas de versiones anteriores describen exclusivamente esas entregas.
