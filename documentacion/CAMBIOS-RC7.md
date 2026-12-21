# SIGE PreU RC7 · Navegación en celulares, tabletas y computadoras

## Cómo moverte

En pantallas de hasta 1050 píxeles, la barra inferior reúne cuatro accesos frecuentes y **Menú**. Los demás módulos siguen en el menú completo. En computadora, pulsa el botón superior izquierdo para ocultar o mostrar el panel lateral. El botón de contraste cambia entre el tema claro y el oscuro.

| Perfil | Accesos rápidos |
|---|---|
| Administrador | Inicio, Matrícula, Alumnos y Finanzas |
| Secretaría | Inicio, Matrícula, Escanear y Pagos |
| Auxiliar | En vivo, Escanear, Horario y Carné |
| Docente | Horario, Notas, Material y Carné |
| Estudiante | Inicio, Horario, Notas y Carné |

Busca una opción escribiendo parte del nombre, con o sin tildes. Con teclado, pulsa `/` para buscar desde fuera de un campo, `Intro` para abrir el primer resultado y `Esc` para limpiar la búsqueda o cerrar el panel. Los botones de retroceso y avance del navegador permiten recorrer los módulos visitados durante la sesión.

## Tareas habituales

- En **Nueva matrícula**, abre **Ir a una sección** para llegar al bloque que necesitas. Puedes consultar **Seguimiento** y volver al formulario sin perder lo escrito. El auxiliar comienza en Seguimiento. Guarda antes de recargar, cerrar sesión o realizar otra operación.
- En los listados con **Ver tabla** o **Ver fichas**, cambia la presentación sin volver a consultar los datos. Las fichas muestran el nombre de cada campo sobre pantallas pequeñas.
- En **Horario**, elige un día o pulsa **Semana** para comparar varios días. El horario completo se desplaza dentro de su propio cuadro.
- En **Carné**, pulsa **Mostrar QR ampliado** para facilitar la lectura en la entrada. Cierra la vista después de usarlo. La descarga y la impresión mantienen el formato original.

## Comprobación de la interfaz

La prueba de navegación usa Google Chrome, Python con Playwright y datos de ejemplo aislados. Desde la carpeta del proyecto, ejecuta `python -m pip install playwright==1.56.0` y después `python scripts/probar_pantallas.py`. Las capturas de muestra se guardan en `vistas/`. También puedes iniciar la comprobación manualmente desde GitHub Actions. El servidor en Railway no necesita Python para funcionar.

La prueba revisa el ancho de la página, el acceso al menú, la matrícula, la consulta del horario y los carnés. Antes de pasar a datos reales, comprueba la cámara y la impresión en los equipos de la sede. Verifica también que la base SQLite y los respaldos estén en almacenamiento persistente. Consulta [la guía de Railway](../NUBE-RAILWAY.md).
