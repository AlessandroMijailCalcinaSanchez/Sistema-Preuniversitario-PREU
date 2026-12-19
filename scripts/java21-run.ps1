param(
    [Parameter(Mandatory=$true)][string]$Jar,
    [Parameter(ValueFromRemainingArguments=$true)][string[]]$ApplicationArguments
)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'jdk21-helpers.ps1')
$jdkHome=Find-PreuJdk21
if (-not $jdkHome) {
  Write-Host 'ERROR: No se encontro JDK 21 completo. Configura PREU_JDK21_HOME.' -ForegroundColor Red
  exit 2
}
$env:JAVA_HOME=$jdkHome
$env:PATH=(Join-Path $jdkHome 'bin')+';'+$env:PATH
$java=Join-Path $jdkHome 'bin\java.exe'
$root=Split-Path -Parent $PSScriptRoot
$jarFile=Join-Path $root $Jar
if (-not (Test-Path -LiteralPath $jarFile -PathType Leaf)) {
  Write-Host "ERROR: No se encontro el JAR: $jarFile" -ForegroundColor Red
  exit 3
}
Write-Host "Iniciando con JDK 21: $jdkHome" -ForegroundColor Green
# No convertir la salida diagnostica del proceso Java en una excepcion de PowerShell.
$ErrorActionPreference='Continue'
& $java '-jar' $jarFile @ApplicationArguments
$exitCode=$LASTEXITCODE
exit $exitCode