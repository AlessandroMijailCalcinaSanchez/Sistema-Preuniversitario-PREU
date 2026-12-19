@echo off
setlocal
cd /d "%~dp0"
echo SIGE PreU - Verificar JDK 21 (PowerShell corregido)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\diagnosticar-java21.ps1"
set "PREU_RESULT=%ERRORLEVEL%"
if not "%PREU_RESULT%"=="0" echo REVISA: JDK 21 no se pudo detectar correctamente.
pause
exit /b %PREU_RESULT%