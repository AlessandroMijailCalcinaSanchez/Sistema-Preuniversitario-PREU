@echo off
setlocal
cd /d "%~dp0"
echo SIGE PreU R5 - verificar politica de claves (sin Maven)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\password-policy-test.ps1"
if errorlevel 1 (
  echo ERROR: El verificador no ha terminado correctamente.
  pause
  exit /b 1
)
echo Pruebas correctas.
pause
