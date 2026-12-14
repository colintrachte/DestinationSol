@echo off
:: Resolve gradlew relative to this script. setup.ps1 checks Java, parses its
:: version and installs a missing JDK before downloading dependencies and compiling.
powershell.exe -NoProfile -File "%~dp0setup.ps1"
exit /b %errorlevel%
