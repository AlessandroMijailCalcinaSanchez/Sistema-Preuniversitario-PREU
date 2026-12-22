@echo off
setlocal
cd /d "%~dp0"
title SIGE PreU 1.0 RC10 - Pruebas Java 21
echo.
echo SIGE PreU 1.0 RC10 - Compilacion y pruebas Maven
call "%~dp0mvnw.cmd" clean verify
if errorlevel 1 (
  echo.
  echo ERROR: No se pudo completar la compilacion o alguna prueba fallo.
  echo Conserva el mensaje completo para diagnosticar la incidencia.
  pause
  exit /b 1
)
if not exist "%~dp0target\sige-preu-java-1.0.0-RC10.jar" (
  echo ERROR: Maven no genero el JAR esperado.
  pause
  exit /b 1
)
echo.
echo OK: Pruebas Maven y paquete Java 1.0 RC10 finalizados.
echo Abre INICIAR-JAVA-WINDOWS.cmd para utilizar el sistema.
pause
exit /b 0
