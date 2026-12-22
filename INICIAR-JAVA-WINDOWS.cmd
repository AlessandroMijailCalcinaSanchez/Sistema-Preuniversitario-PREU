@echo off
setlocal
cd /d "%~dp0"
title SIGE PreU - Java 21 y SQLite
if not defined PREU_DATA_DIR set "PREU_DATA_DIR=%~dp0datos"
if not defined PREU_JAVA_PORT set "PREU_JAVA_PORT=8081"
if not exist "%~dp0target\sige-preu-java-1.0.0-RC11.jar" (
  echo Primera ejecucion: compilando SIGE PreU con JDK 21 y Maven.
  echo Se pueden descargar dependencias de Maven desde Internet.
  call "%~dp0mvnw.cmd" clean verify
  if errorlevel 1 (
    echo ERROR: Fallo Maven. Ejecuta COMPROBAR-JDK21-WINDOWS.cmd y revisa la consola.
    pause
    exit /b 1
  )
)
echo.
echo SIGE PreU Java 21 inicia en http://127.0.0.1:%PREU_JAVA_PORT%
echo SQLite: %PREU_DATA_DIR%\preu.sqlite3
echo No se crea ningun usuario automaticamente.
echo Para entrar o crear el primer administrador, pulsa Ingresar en la portada.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\java21-run.ps1" "target\sige-preu-java-1.0.0-RC11.jar"
set "SIGE_EXIT=%ERRORLEVEL%"
if not "%SIGE_EXIT%"=="0" echo ERROR: No se pudo iniciar Java. Revisa el texto anterior.
pause
exit /b %SIGE_EXIT%
