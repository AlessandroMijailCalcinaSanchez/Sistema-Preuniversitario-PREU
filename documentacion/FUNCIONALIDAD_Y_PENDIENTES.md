# Matriz funcional — SIGE PreU Java R5

El sistema conserva los cinco roles y **39 menús**. Una opción de navegación no significa que todas las subfunciones del ERP original hayan sido homologadas.

| Área | Funciones R5 | Estado |
|---|---|---|
| Acceso | Primer Administrador manual, roles, sesiones, CSRF, claves 6–128, auditoría | Implementado, requiere pruebas reales de seguridad |
| Estudiantes | Padrón, foto opcional, credenciales, QR, archivo/restauración | Implementado con límites funcionales |
| Matrículas | Alta y validación por rol, observación y reenvío, vacantes básicas | Implementado en R5 |
| Becas y pagos | Beca primer mes, mensualidades regulares, registro parcial | Implementado para casos nuevos |
| Horarios | Alta de bloques, prevención de cruces, consulta | Implementado; autogeneración pendiente |
| Asistencia | QR firmado, manual, tolerancias, cierre y faltas por día programado | Implementado; cámara depende de navegador/HTTPS |
| Docentes | Registro, horario, proyección de honorarios, ejercicios | Implementado parcialmente; contabilidad de nómina pendiente |
| Materiales | Subida y descarga de documentos por ciclo y sede | Implementado; antivirus institucional pendiente |
| Simulacros | Ponderaciones UNA, 60/30 preguntas, notas individuales y ranking | Implementado un flujo; equivalencia completa pendiente |
| Portal estudiante | Historial, nota publicada, meta, carné, horario, materiales | Implementado parcialmente |
| Documentos | Impresión desde navegador y guardar como PDF | Informativo; PDF oficial automático pendiente |
| Respaldos | Copia local manual en Windows con la aplicación cerrada | Implementado; restauración automatizada pendiente |
| Datos compartidos | SQLite local, posterior perfil de migración | PostgreSQL y sincronización pendiente |

Conservar R4.1 o cualquier versión institucional operativa como respaldo. No tomar esta matriz como certificación de un sistema de producción.
