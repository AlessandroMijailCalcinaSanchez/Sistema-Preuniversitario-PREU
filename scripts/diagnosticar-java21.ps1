$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'jdk21-helpers.ps1')
$jdkHome=Find-PreuJdk21
if (-not $jdkHome) {
    Write-Host 'ERROR: No se encontro un JDK 21 completo.' -ForegroundColor Red
    Write-Host 'Configura PREU_JDK21_HOME con la carpeta raiz que contiene bin\java.exe y bin\javac.exe.'
    exit 2
}
Write-Host "JDK 21 detectado correctamente: $jdkHome" -ForegroundColor Green
Write-Host (Get-PreuJavaVersion -Executable (Join-Path $jdkHome 'bin\java.exe'))
Write-Host "Compilador encontrado: $(Join-Path $jdkHome 'bin\javac.exe')"
Write-Host 'El control de Java no requiere instalar Maven ni modificar variables globales.'
exit 0