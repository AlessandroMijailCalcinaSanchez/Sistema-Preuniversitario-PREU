# Funciones compatibles con Windows PowerShell 5.1 y PowerShell 7.
# java -version escribe normalmente por STDERR; invocarlo directamente
# cuando ErrorActionPreference=Stop provoca NativeCommandError en PS 5.1.
function Get-PreuJavaVersion {
    param([Parameter(Mandatory=$true)][string]$Executable)
    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.FileName = $Executable
    $info.Arguments = '-version'
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $info
    try {
        if (-not $process.Start()) { return $null }
        $stderr = $process.StandardError.ReadToEnd()
        $stdout = $process.StandardOutput.ReadToEnd()
        $process.WaitForExit()
        if ($process.ExitCode -ne 0) { return $null }
        return ($stderr + "`n" + $stdout).Trim()
    } catch {
        return $null
    } finally {
        $process.Dispose()
    }
}

function Find-PreuJdk21 {
    $roots = New-Object 'System.Collections.Generic.List[string]'
    foreach ($envName in @('PREU_JDK21_HOME', 'JAVA_HOME')) {
        $value = [Environment]::GetEnvironmentVariable($envName)
        if (-not [string]::IsNullOrWhiteSpace($value)) { $roots.Add($value.Trim('"')) }
    }
    foreach ($base in @("${env:ProgramFiles}\Eclipse Adoptium", "${env:ProgramFiles}\Java", "${env:ProgramFiles}\Microsoft", "${env:ProgramFiles}\Amazon Corretto", "${env:ProgramFiles}\BellSoft", "${env:ProgramFiles}\Zulu")) {
        if (-not (Test-Path -LiteralPath $base -PathType Container)) { continue }
        foreach ($dir in @(Get-ChildItem -LiteralPath $base -Directory -ErrorAction SilentlyContinue)) {
            $roots.Add($dir.FullName)
        }
    }
    if ($env:PATH) {
        foreach ($item in $env:PATH.Split(';')) {
            if ([string]::IsNullOrWhiteSpace($item)) { continue }
            $folder = $item.Trim('"')
            if (Test-Path -LiteralPath (Join-Path $folder 'javac.exe') -PathType Leaf) {
                $roots.Add((Split-Path -Parent $folder))
            }
        }
    }
    foreach ($candidate in @($roots | Select-Object -Unique)) {
        $java = Join-Path $candidate 'bin\java.exe'
        $javac = Join-Path $candidate 'bin\javac.exe'
        if (-not (Test-Path -LiteralPath $java -PathType Leaf)) { continue }
        if (-not (Test-Path -LiteralPath $javac -PathType Leaf)) { continue }
        $version = Get-PreuJavaVersion -Executable $java
        if ($version -match '(?:openjdk|java)\s+version\s+"21(?:\.|"|\+)') {
            return $candidate
        }
    }
    return $null
}