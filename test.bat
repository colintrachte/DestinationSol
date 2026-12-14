@echo off
setlocal
:: Run from any directory or double-click in Explorer, even on another drive.
:: test.bat runs all modules in one Gradle invocation. test.bat engine includes
:: engine tests. Gradle discovers modules and checks the inherited Java PATH.
set "ENGINE="
if /i "%~1"=="engine" set "ENGINE=-IncludeEngine"
powershell.exe -NoProfile -File "%~dp0test.ps1" %ENGINE%
exit /b %errorlevel%
