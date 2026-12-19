# SIGE PreU Java 21 R4.1 — verificación de política de contraseñas

## Implementado

- Una única política Java (`PasswordPolicy`) para contraseñas elegidas manualmente: de **6 a 128 caracteres Unicode**.
- Ningún requisito de combinar tipos de caracteres: admite únicamente dígitos, únicamente letras, únicamente símbolos, o mezcla.
- Se aplica al asistente de creación del primer administrador y al cambio de contraseñas desde cuenta autenticada.
- Confirmación de contraseña al crear administrador; cambio exige una clave distinta de la anterior.
- Los hashes PBKDF2 y la generación de contraseñas temporales aleatorias no se alteran.
- Formularios actualizados con ayuda visible, longitud mínima y validación adicional en JavaScript; el servidor Java vuelve a validar.
- El artefacto Maven pasa a `0.2.1-CLAVE6`, con referencias del iniciador sincronizadas para no reutilizar el JAR antiguo.

## Pruebas locales realizadas

- `javac` JDK 21: compilación de todas las clases Java de aplicación contra clases **simuladas** de Spring/JDBC/Servlet, solo verificación sintáctica.
- `CoreContractSelfTest` ejecutado con JDK 21: **24 comprobaciones superadas**.
- `PasswordPolicySelfTest` ejecutado con JDK 21: **15 comprobaciones superadas** (números, letras, símbolos, Unicode y límites).
- `node --check`: JavaScript válido.
- Inspección de referencias del JAR y ausencia de antiguas reglas de 12 caracteres en los formularios.

## Limitaciones

- No fue posible compilar Maven con dependencias Spring reales en este entorno.
- **Pendiente en Windows:** ejecutar `COMPILAR-JAVA-WINDOWS.cmd`, `VERIFICAR-CLAVES-JAVA-WINDOWS.cmd` y probar la creación y renovación de claves en una instalación de prueba.
- Esta entrega cambia únicamente la política de contraseñas; no completa los módulos institucionales todavía pendientes de la versión R4.

## Protección de datos

Conserva la base `datos/preu.sqlite3` y cualquier dato propio al actualizar. El ZIP **no contiene usuarios ni base SQLite precargada**. La nueva versión del JAR obliga a Maven a recompilar sin borrar datos.
