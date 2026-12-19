$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'jdk21-helpers.ps1')
$jdkHome = Find-PreuJdk21
if (-not $jdkHome) { Write-Host 'ERROR: No se encontro un JDK 21 valido.' -ForegroundColor Red; exit 2 }
$classes = Join-Path $root 'verificacion-claves'
New-Item -Path $classes -ItemType Directory -Force | Out-Null
$javac = Join-Path $jdkHome 'bin\javac.exe'
$java = Join-Path $jdkHome 'bin\java.exe'
$source = Join-Path $root 'src\main\java\pe\preu\javaapp\PasswordPolicy.java'
$test = Join-Path $root 'scripts\PasswordPolicySelfTest.java'
Write-Host 'JDK 21 localizado. Compilando verificacion de claves...' -ForegroundColor Green
# PowerShell 5.1 puede tratar STDERR de herramientas Java como errores; use el codigo de salida.
$ErrorActionPreference = 'Continue'
& $javac '-encoding' 'UTF-8' '-d' $classes $source $test
$code = $LASTEXITCODE
if ($code -ne 0) { Write-Host 'ERROR: Fallo javac' -ForegroundColor Red; exit $code }
& $java '-cp' $classes 'PasswordPolicySelfTest'
$code = $LASTEXITCODE
if ($code -ne 0) { Write-Host 'ERROR: Fallo la prueba' -ForegroundColor Red; exit $code }
Write-Host 'Politica de contrasenas R4.1 comprobada.' -ForegroundColor Green
exit 0
