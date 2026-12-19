@echo off
setlocal
cd /d "%~dp0"
echo Verificacion de utilidades Java 21 SIN Maven
if not exist "target\verificador" mkdir "target\verificador"
javac -encoding UTF-8 -d "target\verificador" "src\main\java\pe\preu\javaapp\CoreCrypto.java" "src\main\java\pe\preu\javaapp\AccessRules.java" "scripts\CoreContractSelfTest.java"
if errorlevel 1 (echo ERROR: revisa JDK 21 completo. & pause & exit /b 1)
java -cp "target\verificador" CoreContractSelfTest
pause
