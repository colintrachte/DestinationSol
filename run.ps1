#Requires -Version 5.1
<#
.SYNOPSIS
    Launches DestinationSol from source via Gradle.
    Run setup.ps1 first if this is a fresh clone.
#>

# Resolve the project root here. The Gradle wrapper checks JAVA_HOME and PATH.
$ErrorActionPreference = 'Stop'
$logFile = Join-Path $PSScriptRoot "destinationsol.log"
Write-Host "Starting DestinationSol..." -ForegroundColor Cyan
Write-Host "Log file: $logFile"
Write-Host ""

& (Join-Path $PSScriptRoot 'gradlew.bat') -p $PSScriptRoot :desktop:run
$exitCode = $LASTEXITCODE

if ($exitCode -ne 0) {
    Write-Host ""
    Write-Host "The game exited with an error (code $exitCode)." -ForegroundColor Red
    Write-Host "Check $logFile for the full crash log."
}

exit $exitCode
