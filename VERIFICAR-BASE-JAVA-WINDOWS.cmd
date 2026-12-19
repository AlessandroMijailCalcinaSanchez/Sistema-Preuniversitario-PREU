@echo off
setlocal
cd /d "%~dp0"
echo SIGE PreU Java 21 - Verificacion de contratos Java
call "%~dp0VERIFICAR-CONTRATOS-JAVA-WINDOWS.cmd"
if errorlevel 1 exit /b 1
echo Para ejecutar la integracion completa: COMPILAR-JAVA-WINDOWS.cmd
