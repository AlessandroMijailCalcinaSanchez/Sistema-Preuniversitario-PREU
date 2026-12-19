param([Parameter(ValueFromRemainingArguments=$true)][string[]]$MavenArgs)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $root
. (Join-Path $PSScriptRoot 'jdk21-helpers.ps1')

$jdk = Find-PreuJdk21
if (-not $jdk) {
  Write-Host 'ERROR: No se encontro JDK 21 completo (java.exe y javac.exe).' -ForegroundColor Red
  Write-Host 'Indica PREU_JDK21_HOME con la carpeta principal del JDK 21.'
  exit 2
}
$env:JAVA_HOME = $jdk
$env:PATH = (Join-Path $jdk 'bin') + ';' + $env:PATH
Write-Host "JDK 21 verificado: $jdk" -ForegroundColor Green

# Utiliza primero Maven 3.9.11 ya descargado para este proyecto.
$version='3.9.11'
$base=Join-Path $env:LOCALAPPDATA 'SIGE-PreU\tools\maven'
$mavenHome=Join-Path $base "apache-maven-$version"
$exe=Join-Path $mavenHome 'bin\mvn.cmd'
if (!(Test-Path -LiteralPath $exe -PathType Leaf)) {
  New-Item -Path $base -ItemType Directory -Force | Out-Null
  # Windows PowerShell 5.1 necesita TLS 1.2 en algunas instalaciones.
  [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
  $u="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$version/apache-maven-$version-bin.zip"
  $archive=Join-Path $base "apache-maven-$version-bin.zip"
  $checksum="$archive.sha512"
  Write-Host 'Descargando Maven 3.9.11 por HTTPS y comprobando SHA-512...'
  try {
    Invoke-WebRequest -Uri $u -OutFile $archive -UseBasicParsing
    Invoke-WebRequest -Uri ($u+'.sha512') -OutFile $checksum -UseBasicParsing
    $expected=((Get-Content -LiteralPath $checksum -Raw).Trim().Split(' ',[StringSplitOptions]::RemoveEmptyEntries)[0]).ToUpperInvariant()
    $actual=(Get-FileHash -LiteralPath $archive -Algorithm SHA512).Hash.ToUpperInvariant()
    if($expected -notmatch '^[A-F0-9]{128}$' -or $actual -ne $expected){throw 'SHA-512 Maven invalido; descarga abortada.'}
    Expand-Archive -LiteralPath $archive -DestinationPath $base -Force
  } finally {
    Remove-Item -LiteralPath $archive,$checksum -ErrorAction SilentlyContinue
  }
}
if(!(Test-Path -LiteralPath $exe -PathType Leaf)){throw 'Maven no se instalo correctamente.'}
# Dejar que Maven emita avisos por STDERR sin que PowerShell 5.1 interrumpa el proceso.
$ErrorActionPreference='Continue'
& $exe @MavenArgs
$exitCode=$LASTEXITCODE
exit $exitCode