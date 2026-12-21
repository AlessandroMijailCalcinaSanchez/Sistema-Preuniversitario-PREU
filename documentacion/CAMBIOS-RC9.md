# Protección de datos · RC9

En **Administrador → Respaldos** puedes revisar dónde se guardan los datos y cuándo se hizo la última copia. El historial muestra primero las copias más recientes y utiliza la hora de Lima.

| Indicador | Qué hacer |
|---|---|
| Volumen conectado | Railway tiene el volumen montado. Verifica también la continuidad tras un despliegue. |
| Disco del servidor | En una PC, conserva las carpetas de datos y respaldos al actualizar. En otro proveedor, comprueba que el disco sea persistente. |
| Verificada hoy | La copia automática pasó las comprobaciones del sistema. |
| Pendiente | La copia aún no se ha confirmado. Actualiza la vista en unos momentos. |
| Falló la copia o No disponible | Revisa espacio y permisos. Crea una copia manual y guarda una externa. Conserva las anteriores. |
| Queda poco espacio | Revisa la capacidad del disco. El servidor estima cuánto ocupará la copia y reserva 32 MiB de margen antes de iniciarla. |

## Cuándo hacer una copia manual

Antes de actualizar o después de una jornada de matrículas, pulsa **Crear y verificar copia**. Las copias automáticas se hacen al registrar al primer administrador y después una vez al día, con comprobación cada hora mientras funciona el servidor. Una copia diaria no incluye los cambios posteriores a la hora en que se creó.

Las copias contienen la base de datos, fotos, documentos y clave QR. **Verificar** compara todos los archivos con el manifiesto y revisa SQLite. Una copia alterada se rechaza. Las copias automáticas íntegras de 90 días o más se retiran al crear una nueva. Las manuales permanecen hasta que el responsable del servidor las retire. Cada copia ocupa espacio adicional.

## Cómo recuperar una copia

Guarda una copia externa privada. Si pierdes el volumen, sus respaldos internos también se pierden. No publiques los datos ni la clave en GitHub. El sistema no envía copias externas automáticamente.

Con el servicio detenido, en una instalación aislada de Java 21 apunta PREU_DATA_DIR a una carpeta de recuperación distinta del respaldo. Sustituye RUTA_COPIA por la carpeta que contiene SIGE-SHA256.txt.

```shell
java -jar target/sige-preu-java-1.0.0-RC9.jar maintenance verify "RUTA_COPIA"
java -jar target/sige-preu-java-1.0.0-RC9.jar maintenance restore "RUTA_COPIA"
```

Inicia esa copia aislada y comprueba las cuentas, un pago, un carné y los materiales. La restauración conserva una carpeta anterior si ya existía. Para volver a Railway, sigue la [guía de instalación y migración](../NUBE-RAILWAY.md).
