param(
    [ValidateSet('run', 'verify', 'prepare-prod')]
    [string]$Task = 'run',
    [ValidateRange(1, 65535)]
    [int]$Port = 8080,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$MavenHome = $env:MAVEN_HOME
)
$ErrorActionPreference = 'Stop'
$labDirectory = Split-Path -Parent $PSScriptRoot
$repository = Split-Path -Parent (Split-Path -Parent $labDirectory)

# Find tools without changing the machine's PATH or registry.
$ideaDirectories = @(
    Get-ChildItem -Directory -Path 'D:\IntelliJ*', 'C:\Program Files\JetBrains\IntelliJ*',
        "$env:LOCALAPPDATA\Programs\IntelliJ*" -ErrorAction SilentlyContinue
)
$javaCandidates = @($JavaHome) + @($ideaDirectories | ForEach-Object { Join-Path $_.FullName 'jbr' })
$javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
if ($javaCommand) { $javaCandidates += Split-Path -Parent (Split-Path -Parent $javaCommand.Source) }
$jdk = $null
foreach ($candidate in $javaCandidates) {
    if (-not $candidate) { continue }
    $javaExecutable = Join-Path $candidate 'bin\java.exe'
    if (-not (Test-Path -LiteralPath $javaExecutable)) { continue }
    # java -version writes to stderr even on success. Windows PowerShell 5.1
    # turns redirected stderr into NativeCommandError under ErrorActionPreference=Stop.
    $probeInfo = New-Object System.Diagnostics.ProcessStartInfo
    $probeInfo.FileName = $javaExecutable
    $probeInfo.Arguments = '-version'
    $probeInfo.UseShellExecute = $false
    $probeInfo.CreateNoWindow = $true
    $probeInfo.RedirectStandardOutput = $true
    $probeInfo.RedirectStandardError = $true
    $probe = [System.Diagnostics.Process]::Start($probeInfo)
    try {
        $version = $probe.StandardError.ReadToEnd() + $probe.StandardOutput.ReadToEnd()
        $probe.WaitForExit()
        if ($probe.ExitCode -eq 0 -and $version -match 'version "21[\."]') {
            $jdk = $candidate
            break
        }
    } finally { $probe.Dispose() }
}
if (-not $jdk) { throw 'Java 21 is required. Pass -JavaHome <JDK-21 directory>.' }

$mavenCandidates = @()
if ($MavenHome) { $mavenCandidates += Join-Path $MavenHome 'bin\mvn.cmd' }
$mavenCommand = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($mavenCommand) { $mavenCandidates += $mavenCommand.Source }
$mavenCandidates += @($ideaDirectories | ForEach-Object {
    Join-Path $_.FullName 'plugins\maven\lib\maven3\bin\mvn.cmd'
})
$maven = $mavenCandidates | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
if (-not $maven) { throw 'Maven is required. Pass -MavenHome <Maven directory>.' }

if ($Task -ne 'prepare-prod' -and -not $env:CSS_DEV_DB_URL) {
    # Reuse the existing coursework cluster and css database.
    & (Join-Path $repository 'labs\lab-03\tools\start-local-postgres.ps1')
}
$previousJavaHome = $env:JAVA_HOME
try {
    $env:JAVA_HOME = $jdk
    Write-Host "Java 21: $jdk"
    Write-Host "Maven: $maven"
    Push-Location -LiteralPath $labDirectory
    try {
        if ($Task -eq 'verify') { & $maven -q verify }
        elseif ($Task -eq 'prepare-prod') {
            & $maven -q dependency:build-classpath '-Dmdep.outputFile=target/server-runtime-classpath.txt'
            if ($LASTEXITCODE -ne 0) { throw 'Could not resolve the server credentials tool classpath' }
            $serverClassPath = (Get-Content -LiteralPath (Join-Path $labDirectory 'target\server-runtime-classpath.txt') -Raw).Trim()
            & (Join-Path $jdk 'bin\java.exe') --class-path $serverClassPath (Join-Path $PSScriptRoot 'PrepareServerSecrets.java') (Join-Path $repository '.env.render.local')
        }
        else { & $maven spring-boot:run '-Dspring-boot.run.profiles=dev' "-Dspring-boot.run.arguments=--server.port=$Port --server.address=127.0.0.1" }
        if ($LASTEXITCODE -ne 0) { throw "Maven failed with exit code $LASTEXITCODE" }
    } finally { Pop-Location }
} finally { $env:JAVA_HOME = $previousJavaHome }
