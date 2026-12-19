# Cambios de la candidata 1.0 RC1

- Conserva la base R33 y sus módulos, sin cambio destructivo de esquema.
- Elimina la instrucción que desactivaba el cambio obligatorio de contraseña en cada arranque; nuevas cuentas y restablecimientos lo exigen.
- Limita longitud de entrada de contraseña y memoria del registro de intentos; reserva intentos antes de verificar para reducir evasión concurrente. El límite es por usuario y proceso, no reemplaza protección perimetral.
- Limpia sesiones expiradas al iniciar sesión; cookie segura en HTTPS; cabeceras contra enmarcado y detección de tipo; cámara del propio origen permitida.
- Diagnóstico administrativo con quick_check y foreign_key_check de SQLite; no equivale a certificación.
- Cierre ordenado y errores sin trazas; primera compilación de arranque ejecuta pruebas.
- Se agregan pruebas JUnit de persistencia de cambio de clave y cabeceras (pendientes de Maven).
- Se conserva el catálogo real de R33: 47 entradas de menú según AccessRules, no se eliminan opciones para volver al objetivo histórico de 40.

## Verificación en este entorno
Java 21: disponible. Pruebas autónomas: 24 contratos y 15 contraseñas superados. Sintaxis de todos los JS comprobada con Node. Maven no instalado y DNS de repositorio Maven inaccesible: compilación Spring Boot, JUnit, pruebas de integración y Windows pendientes. No se garantiza ausencia de errores ni equivalencia completa con el ERP anterior.
