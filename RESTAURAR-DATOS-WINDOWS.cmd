@echo off
setlocal
cd /d "%~dp0"
title SIGE PreU - Restaurar datos
echo Cierra SIGE PreU antes del mantenimiento.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\maintenance.ps1" -Operation restore
set "SIGE_EXIT=%ERRORLEVEL%"
if not "%SIGE_EXIT%"=="0" echo La operacion no se completo. Revisa el mensaje anterior.
pause
exit /b %SIGE_EXIT%
