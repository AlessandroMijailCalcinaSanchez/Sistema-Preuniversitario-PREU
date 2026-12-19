# Verificación técnica de SIGE PreU Java 21 — R5

## Pruebas ejecutadas durante la preparación del paquete

- **10 escenarios de interfaz**: cinco roles institucionales, cada uno en ancho de escritorio (1440 px) y celular (390 px). Se comprobó la navegación con 12/12/5/5/6 opciones, renderizado inicial y ausencia de errores JavaScript. La prueba utilizó un navegador automatizado y respuestas HTTP simuladas; no corresponde a una prueba del backend conectado.
- **8 comprobaciones SQLite** con datos exclusivamente ficticios: esquema nuevo con cero cuentas, primer mes con beca, meses posteriores con mensualidad regular, candidatos de faltas, cruces horarios, consulta de materiales, exclusión de expedientes archivados, observaciones de matrículas y preguntas de simulacros. Se verificó la integridad de SQLite.
- **JavaScript:** `node --check src/main/resources/static/app.js` finalizó sin errores.
- **Java 21:** todas las clases de `src/main/java` pasaron la compilación de tipos con `javac --release 21` usando clases auxiliares simuladas para sustituir Spring y ZXing en este entorno. **No es equivalente a una compilación real del proyecto con dependencias de Maven.**
- **Catálogo UNA Puno:** validación independiente de 60 preguntas por cada una de las áreas Ingenierías, Biomédicas y Sociales, con un máximo de 3000 puntos según los factores entregados por la institución. La referencia normativa externa requiere validación antes de usarla oficialmente.
- **Paquete ZIP:** comprobación de integridad del contenedor, exclusión de archivos de base de datos y credenciales reales y sincronización de la versión Maven y el iniciador Windows.

## Pruebas obligatorias en Windows antes de producir datos reales

1. Ejecuta `COMPROBAR-JDK21-WINDOWS.cmd` y `VERIFICAR-R5-WINDOWS.cmd` con Internet disponible para Maven.
2. Verifica que `INICIAR-JAVA-WINDOWS.cmd` inicie el JAR real y que se abra `http://127.0.0.1:8081`.
3. Comprueba creación de un único Administrador General en la base nueva, inicio de sesión y sesiones CSRF.
4. Crea dos sedes, ciclos, salones y cuentas de personal autorizadas; valida aislamiento por sede.
5. Con datos inventados, crea y aprueba matrículas; prueba beca parcial y total, foto opcional, «Sin carrera», cuentas de estudiantes y pagos parciales.
6. Prueba asistencia por QR, código manual, faltas y cierre; comprueba que el Administrador no puede marcar.
7. Prueba simulacros y ponderaciones antes de publicar; compara los resultados con un cálculo independiente, incluido un examen parcial.
8. Verifica que la actualización desde R4.1 usa una **copia** de SQLite y no modifica pagos o expedientes previos; conserva también `qr-signing.key`, fotografías y materiales.
9. Prueba el escáner en un teléfono real solo mediante HTTPS confiable. `localhost` y `127.0.0.1` de la computadora no son direcciones alcanzables directamente desde otro dispositivo.
10. Verifica respaldo y recuperación de datos después de detener el servidor. No expongas el sistema a Internet antes de concluir un análisis de seguridad y cumplimiento de protección de datos.

## Límites declarados

No se ha ejecutado la compilación completa de Spring Boot con Maven en este entorno. No se ha auditado el sistema para producción, no existe garantía de equivalencia completa con las versiones Python históricas y los componentes pendientes figuran en `FUNCIONALIDAD_Y_PENDIENTES.md`. El paquete es una base de pruebas funcional ampliada, no una certificación institucional final.
