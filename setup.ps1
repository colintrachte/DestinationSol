#Requires -Version 5.1
<#
.SYNOPSIS
    Checks the pinned daemon JDK, installs it if Java is missing, then
    downloads all Gradle dependencies and compiles DestinationSol. Run once
    after a fresh clone.
#>

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

Write-Host "=== DestinationSol Setup ===" -ForegroundColor Cyan
Write-Host ""

# Resolve the project root from this script, even when started from Explorer.
$wrapper = Join-Path $PSScriptRoot 'gradlew.bat'
$daemon = Get-Content -LiteralPath (Join-Path $PSScriptRoot 'gradle/gradle-daemon-jvm.properties') -Raw |
    ConvertFrom-StringData
$required = [int]$daemon.toolchainVersion
if ($required -le 0) { throw 'Missing Gradle daemon toolchainVersion.' }

# Check JAVA_HOME first, matching gradlew.bat, then Java on PATH.
if ($env:JAVA_HOME) {
    $java = Join-Path $env:JAVA_HOME 'bin/java.exe'
    if (-not (Test-Path -LiteralPath $java)) { throw 'JAVA_HOME must point to an installed JDK.' }
} else {
    $java = Get-Command java.exe -ErrorAction SilentlyContinue
}

# Gradle's daemon JVM needs a locally installed toolchain when no download
# URL is configured. Avoid installing a second JDK just because PATH points
# at a different launcher. Gradle can discover other installed JDKs.
if (-not $java) {
    Write-Host "Java was not found. Installing JDK $required via winget..."
    & winget install --id "EclipseAdoptium.Temurin.$required.JDK" --exact --silent --accept-package-agreements --accept-source-agreements
    if ($LASTEXITCODE -ne 0) { throw "Install JDK $required and run setup again." }
    Write-Host "Open a new terminal and run setup again to compile."
    exit 0
}

# Parse the major version from java -version, which writes to stderr.
# Windows PowerShell interprets redirected native stderr as error records.
function Get-JavaMajorVersion {
    $ErrorActionPreference = 'Continue'
    $versionText = (& $java -version 2>&1 | Out-String)
    if ($LASTEXITCODE -ne 0 -or $versionText -notmatch 'version "(?:1\.)?(\d+)') {
        throw "Cannot determine the Java version from $java."
    }
    return [int]$Matches[1]
}
$major = Get-JavaMajorVersion
if ($major -lt 17) { throw "Gradle requires Java 17 or newer to start. Select JDK $required in JAVA_HOME." }

# Download all Gradle dependencies and compile.
Write-Host "Java launcher $major, daemon JDK $required. Compiling DestinationSol..."
& $wrapper -p $PSScriptRoot :desktop:classes
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "Build failed. See the output above for details." -ForegroundColor Red
    Write-Host "Common causes:"
    Write-Host "  - No internet connection (Gradle needs to download dependencies)"
    Write-Host "  - Corporate proxy blocking Maven Central"
    exit $LASTEXITCODE
}

Write-Host ""
Write-Host "Setup complete!" -ForegroundColor Green
Write-Host "Run run.bat (Command Prompt) or .\run.ps1 (PowerShell) to launch the game."
