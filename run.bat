@echo off
setlocal
:: The script resolves the project root and the wrapper checks Java.
powershell.exe -NoProfile -File "%~dp0run.ps1"
exit /b %errorlevel%
