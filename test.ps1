#Requires -Version 5.1
<#
.SYNOPSIS
    Runs the test suite for every module under modules/ (auto-discovered), in a
    single Gradle invocation. Use -IncludeEngine to also run the engine tests.

.PARAMETER IncludeEngine
    Also run :engine:test (slower; pulls in headless libGDX).

.PARAMETER Rerun
    Force tests to re-run even if Gradle thinks they are up to date.

.EXAMPLE
    .\test.ps1
    .\test.ps1 -IncludeEngine
    .\test.ps1 -Rerun
#>
param(
    [switch]$IncludeEngine,
    [switch]$Rerun
)

$ErrorActionPreference = 'Stop'
# Resolve the project root from the script. Gradle checks JAVA_HOME and PATH
# and discovers every module through the same settings used by the build.
$modulesRoot = Join-Path $PSScriptRoot 'modules'

# Build the task list in one invocation. --continue ensures one failing
# module does not hide the others.
$gradleArgs = @('-p', $modulesRoot, 'test', '--continue')
if ($IncludeEngine) { $gradleArgs += ':engine:test' }
if ($Rerun) { $gradleArgs += '--rerun-tasks' }
& (Join-Path $PSScriptRoot 'gradlew.bat') @gradleArgs
$exitCode = $LASTEXITCODE

# Point at the HTML reports for the selected suites.
Write-Host "Module reports under $modulesRoot\<module>\build\reports\tests\test\index.html"
if ($IncludeEngine) {
    Write-Host "Engine report at $PSScriptRoot\engine\build\reports\tests\test\index.html"
}
exit $exitCode
