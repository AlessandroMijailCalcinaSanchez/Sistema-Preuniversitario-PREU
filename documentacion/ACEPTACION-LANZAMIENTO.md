# Acta de aceptación — SIGE PreU 1.0 RC10

Responsable: __________________ Fecha: __________ Equipo: __________

Ejecutar con una base de prueba separada, sin datos personales reales. Marcar solo resultados observados. Cualquier fallo crítico bloquea el lanzamiento.

| Prueba | Resultado esperado | Resultado |
|---|---|---|
| Maven clean verify | Compilación y todas las pruebas exitosas | Pendiente |
| Instalación limpia | Cero usuarios y estudiantes; primer administrador local | Pendiente |
| Reinicio | Datos y obligación de cambio de clave conservados | Pendiente |
| Sesión | Clave incorrecta limitada; CSRF; cierre y expiración | Pendiente |
| Roles y sedes | Acceso directo a API ajena rechazado; administrador no marca asistencia | Pendiente |
| Matrícula | Admin/secretaría validan automáticamente; auxiliar queda pendiente; secretaría de su sede aprueba | Pendiente |
| Pagos | Matrícula y mensualidad separadas; beca solo primer mes; pagos anulados excluidos | Pendiente |
| Vigencia | Probar 8, 7, 0 y -1 días; contrastar con asistencia | Pendiente |
| Horarios | Cinco programas; docentes distintos; cruces bloqueados; tarifa S/ 25.50 | Pendiente |
| Simulacros | 60/30 preguntas, ponderaciones, ranking, publicación y permisos | Pendiente |
| Materiales | Carga, revisión y descarga solo autorizada | Pendiente |
| Portada | Fotos múltiples, videos aleatorios, móvil y escritorio | Pendiente |
| QR | Cámara vertical HTTPS, manual, duplicados, entradas y salidas | Pendiente |
| Respaldo | Copia verificada y restauración en carpeta separada | Pendiente |
| Actualización desde la versión anterior | Comparar conteos, saldos y archivos antes/después | Pendiente |
| Concurrencia | Dos operadores simultáneos sin duplicados ni pérdida de pagos | Pendiente |
| Privacidad | Revisar publicación de datos, consentimiento de imágenes y acceso de menores | Pendiente |
| Red | HTTPS válido, acceso restringido, sin puerto directo a Internet | Pendiente |

## Operación
- Mantener respaldos cifrados fuera del equipo y ensayar restauración periódicamente.
- No compartir cuentas; revisar permisos y bajas del personal.
- Confirmar contactos, tarifas, horarios y reglas académicas con la dirección.
- Para dos sedes, utilizar una instancia central protegida; no compartir el archivo SQLite por una carpeta de red ni sincronizarlo en vivo.
- Ante fallo, detener el servicio, preservar datos y registros, diagnosticar y restaurar solo con autorización. No sobrescribir una base con pagos posteriores sin conciliación.

Aprobación técnica: __________ Dirección: __________
