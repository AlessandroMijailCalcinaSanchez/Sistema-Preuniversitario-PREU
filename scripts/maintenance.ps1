param(
    [Parameter(Mandatory=$true)]
    [ValidateSet('backup','verify','restore')][string]$Operation
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $root
$jar = 'target\sige-preu-java-1.0.0-RC10.jar'
if (-not (Test-Path -LiteralPath (Join-Path $root $jar) -PathType Leaf)) {
    Write-Host 'Primera ejecucion: compilando SIGE PreU con Java 21 y Maven.'
    & (Join-Path $root 'mvnw.cmd') -DskipTests package
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
$env:PREU_DATA_DIR = Join-Path $root 'datos'
$backupPath = Join-Path $root 'respaldos'
if ($Operation -ne 'backup') {
    $backupPath = (Read-Host 'Ruta completa de la carpeta SIGE-PreU del respaldo').Trim().Trim('"')
    if ([string]::IsNullOrWhiteSpace($backupPath)) { exit 1 }
}
if ($Operation -eq 'restore') {
    Write-Host "Datos de destino: $env:PREU_DATA_DIR"
    Write-Host 'La carpeta actual se conservara con la fecha de la restauracion.'
    if ((Read-Host 'Escribe RESTAURAR para confirmar') -cne 'RESTAURAR') { exit 1 }
}
& (Join-Path $PSScriptRoot 'java21-run.ps1') $jar maintenance $Operation $backupPath
exit $LASTEXITCODE
