@echo off
setlocal
cd /d "%~dp0"
echo SIGE PreU - compilar codigo Java 21 y preparar dependencias Maven
call "%~dp0mvnw.cmd" clean test package
if errorlevel 1 (
  echo ERROR: Maven/JDK 21 no pudo compilar el proyecto.
  pause
  exit /b 1
)
echo Compilacion exitosa. JAR disponible en target.
pause
exit /b 0
